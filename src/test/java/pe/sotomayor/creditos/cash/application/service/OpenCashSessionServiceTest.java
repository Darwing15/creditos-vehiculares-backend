package pe.sotomayor.creditos.cash.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.cash.application.dto.request.OpenCashSessionRequest;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.service.CashBranchLock;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OpenCashSessionServiceTest {

    private static final long BRANCH = 8;
    private static final long ACTOR = 3;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneOffset.UTC);

    @Mock
    private CashSessionRepository sessions;
    @Mock
    private CashBranchLock branchLock;

    private final CurrentBranchProvider branches = () -> BRANCH;
    private final CurrentUserProvider users = () -> ACTOR;

    @Test
    void shouldSaveOpeningForAuthenticatedBranchWhenNoSessionIsOpen() {

        /* Arrange */

        var request = new OpenCashSessionRequest(UUID.randomUUID(), new BigDecimal("100.05"));
        var service = service();
        var saved = ArgumentCaptor.forClass(CashSession.class);

        /* Act */

        service.open(request);

        /* Assert */

        var order = inOrder(branchLock, sessions);
        order.verify(branchLock).lockActiveBranch(BRANCH);
        order.verify(sessions).findByBranchIdAndOpeningRequestId(BRANCH, request.requestId());
        order.verify(sessions).existsByBranchIdAndClosedAtIsNull(BRANCH);
        order.verify(sessions).save(saved.capture());
        assertThat(saved.getValue().getOpeningAmount()).isEqualByComparingTo("100.05");
        assertThat(saved.getValue().getOpenedBy()).isEqualTo(ACTOR);
        assertThat(saved.getValue().getBranchId()).isEqualTo(BRANCH);
        assertThat(saved.getValue().getOpenedAt()).isEqualTo(OffsetDateTime.now(CLOCK));
    }

    @Test
    void shouldRecognizeSameOpeningRequestWithoutSavingAgain() {

        /* Arrange */

        var request = new OpenCashSessionRequest(UUID.randomUUID(), new BigDecimal("20.00"));
        var previous = CashSession.open(BRANCH, ACTOR, request.requestId(), new BigDecimal("20"), OffsetDateTime.now(CLOCK));
        when(sessions.findByBranchIdAndOpeningRequestId(BRANCH, request.requestId())).thenReturn(Optional.of(previous));

        /* Act */

        service().open(request);

        /* Assert */

        var order = inOrder(branchLock, sessions);
        order.verify(branchLock).lockActiveBranch(BRANCH);
        order.verify(sessions).findByBranchIdAndOpeningRequestId(BRANCH, request.requestId());
        verifyNoMoreInteractions(sessions);
    }

    @Test
    void shouldRejectNewOpeningWhenBranchAlreadyHasAnOpenSession() {

        /* Arrange */

        var request = new OpenCashSessionRequest(UUID.randomUUID(), BigDecimal.ZERO);
        when(sessions.existsByBranchIdAndClosedAtIsNull(BRANCH)).thenReturn(true);

        /* Act */

        var failure = catchThrowableOfType(ConflictException.class, () -> service().open(request));

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.CASH_SESSION_ALREADY_OPEN);
    }

    private OpenCashSessionService service() {
        return new OpenCashSessionService(sessions, branches, users, branchLock, Mappers.getMapper(CashMapper.class), CLOCK);
    }
}
