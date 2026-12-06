package pe.sotomayor.creditos.cash.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.cash.application.dto.request.RegisterCashTransactionRequest;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.model.entity.CashTransaction;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegisterCashTransactionServiceTest {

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
    void shouldSaveExpenseWhenItEqualsAvailableCash() {

        /* Arrange */

        var request = new RegisterCashTransactionRequest(UUID.randomUUID(), CashTransactionKind.EXPENSE,
                new BigDecimal("5.25"), " SERVICIOS ");
        when(sessions.findByIdAndBranchId(SESSION, BRANCH)).thenReturn(Optional.of(session()));
        when(transactions.getTotals(SESSION))
                .thenReturn(new CashTotals(SESSION, new BigDecimal("2.00"), new BigDecimal("6.75"), 2));

        /* Act */

        service().register(SESSION, request);

        /* Assert */

        var movement = ArgumentCaptor.forClass(CashTransaction.class);
        verify(transactions).save(movement.capture());
        assertThat(movement.getValue().getDescription()).isEqualTo("SERVICIOS");
        assertThat(movement.getValue().getRecordedBy()).isEqualTo(ACTOR);
        assertThat(movement.getValue().getAmount()).isEqualByComparingTo("5.25");
    }

    @Test
    void shouldRejectExpenseWhenItExceedsAvailableCash() {

        /* Arrange */

        var request = new RegisterCashTransactionRequest(UUID.randomUUID(), CashTransactionKind.EXPENSE,
                new BigDecimal("10.01"), "SERVICIOS");
        when(sessions.findByIdAndBranchId(SESSION, BRANCH)).thenReturn(Optional.of(session()));
        when(transactions.getTotals(SESSION)).thenReturn(CashTotals.empty(SESSION));

        /* Act */

        var failure = catchThrowableOfType(ConflictException.class, () -> service().register(SESSION, request));

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.CASH_INSUFFICIENT_BALANCE);
        verify(transactions, never()).save(any());
    }

    @Test
    void shouldAcceptRetryOfRecordedMovementWhenSessionHasSinceClosed() {

        /* Arrange */

        var request = new RegisterCashTransactionRequest(UUID.randomUUID(), CashTransactionKind.INCOME,
                new BigDecimal("5.00"), " INGRESO ");
        var previous = CashTransaction.create(SESSION, ACTOR, request.requestId(), request.kind(),
                new BigDecimal("5"), "INGRESO", NOW.minusHours(1));
        var closed = session();
        closed.close(ACTOR, UUID.randomUUID(), new BigDecimal("15.00"), 1,
                new CashTotals(SESSION, previous.getAmount(), BigDecimal.ZERO, 1), NOW);
        when(sessions.findByIdAndBranchId(SESSION, BRANCH)).thenReturn(Optional.of(closed));
        when(transactions.findBySessionIdAndRequestId(SESSION, request.requestId())).thenReturn(Optional.of(previous));

        /* Act */

        service().register(SESSION, request);

        /* Assert */

        verify(transactions, never()).getTotals(SESSION);
        verify(transactions, never()).save(any());
    }

    private CashSession session() {
        return CashSession.open(BRANCH, ACTOR, UUID.randomUUID(), new BigDecimal("10.00"), NOW.minusHours(2));
    }

    private RegisterCashTransactionService service() {
        return new RegisterCashTransactionService(sessions, transactions, () -> BRANCH, () -> ACTOR,
                branchLock, Mappers.getMapper(CashMapper.class), CLOCK);
    }
}
