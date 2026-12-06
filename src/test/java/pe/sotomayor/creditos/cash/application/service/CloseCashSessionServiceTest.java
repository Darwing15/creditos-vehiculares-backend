package pe.sotomayor.creditos.cash.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.cash.application.dto.request.CloseCashSessionRequest;
import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;
import pe.sotomayor.creditos.cash.domain.service.CashBranchLock;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;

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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CloseCashSessionServiceTest {

    private static final long SESSION = 1;
    private static final long BRANCH = 8;
    private static final long ACTOR = 3;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    @Mock
    private CashSessionRepository sessions;
    @Mock
    private CashTransactionRepository transactions;
    @Mock
    private CashBranchLock branchLock;

    @Test
    void shouldCloseWithCountedCashWhenMovementsHaveNotChanged() {

        /* Arrange */

        var session = CashSession.open(BRANCH, ACTOR, UUID.randomUUID(), new BigDecimal("35.00"), NOW.minusHours(2));
        var totals = new CashTotals(SESSION, new BigDecimal("5.00"), new BigDecimal("4.00"), 2);
        when(sessions.findByIdAndBranchId(SESSION, BRANCH)).thenReturn(Optional.of(session));
        when(transactions.getTotals(SESSION)).thenReturn(totals);
        var request = new CloseCashSessionRequest(UUID.randomUUID(), new BigDecimal("34.50"), 2L);

        /* Act */

        service().close(SESSION, request);

        /* Assert */

        var order = inOrder(branchLock, sessions, transactions);
        order.verify(branchLock).lockActiveBranch(BRANCH);
        order.verify(sessions).findByIdAndBranchId(SESSION, BRANCH);
        order.verify(transactions).getTotals(SESSION);
        assertThat(session.getClosedAt()).isEqualTo(NOW);
        assertThat(session.getClosedBy()).isEqualTo(ACTOR);
        assertThat(session.difference(totals)).isEqualByComparingTo("-1.50");
    }

    @Test
    void shouldKeepSessionOpenWhenMovementsChangedAfterCounting() {

        /* Arrange */

        var session = CashSession.open(BRANCH, ACTOR, UUID.randomUUID(), BigDecimal.TEN, NOW.minusHours(2));
        when(sessions.findByIdAndBranchId(SESSION, BRANCH)).thenReturn(Optional.of(session));
        when(transactions.getTotals(SESSION)).thenReturn(new CashTotals(SESSION, BigDecimal.ONE, BigDecimal.ZERO, 1));
        var request = new CloseCashSessionRequest(UUID.randomUUID(), BigDecimal.TEN, 0L);

        /* Act */

        var failure = catchThrowableOfType(ConflictException.class, () -> service().close(SESSION, request));

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.CASH_MOVEMENTS_CHANGED);
        assertThat(session.getClosedAt()).isNull();
    }

    private CloseCashSessionService service() {
        return new CloseCashSessionService(sessions, transactions, () -> BRANCH, () -> ACTOR, branchLock, CLOCK);
    }
}
