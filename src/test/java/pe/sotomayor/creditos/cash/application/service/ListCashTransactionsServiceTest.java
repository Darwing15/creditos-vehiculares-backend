package pe.sotomayor.creditos.cash.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.cash.application.dto.response.CashTransactionResponse;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.domain.exception.CashSessionNotFoundException;
import pe.sotomayor.creditos.cash.domain.model.entity.CashTransaction;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;
import pe.sotomayor.creditos.shared.error.ErrorCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListCashTransactionsServiceTest {

    private static final long BRANCH = 8;
    private static final long SESSION = 1;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-17T15:00:00Z");

    @Mock
    private CashSessionRepository sessions;
    @Mock
    private CashTransactionRepository transactions;

    @Test
    void shouldReportNextPageWhenThereAreMoreThanTwentyFiveMovements() {

        /* Arrange */

        var rows = LongStream.rangeClosed(1, 26).mapToObj(id -> {
            var transaction = CashTransaction.create(SESSION, 3L, UUID.randomUUID(), CashTransactionKind.INCOME,
                    BigDecimal.ONE, "INGRESO", NOW);
            transaction.setId(27 - id);
            return transaction;
        }).toList();
        when(sessions.existsByIdAndBranchId(SESSION, BRANCH)).thenReturn(true);
        when(transactions.findRecentBySessionId(SESSION, 26, 25L)).thenReturn(rows);

        /* Act */

        var result = service().list(SESSION, 1);

        /* Assert */

        assertThat(result.hasNext()).isTrue();
        assertThat(result.items()).hasSize(25).allMatch(item -> item.recordedAt().equals(NOW));
        assertThat(result.items()).extracting(CashTransactionResponse::id).doesNotContain(1L);
    }

    @Test
    void shouldRejectListingWhenSessionDoesNotBelongToBranch() {

        /* Arrange */

        var service = service();

        /* Act */

        var failure = catchThrowableOfType(CashSessionNotFoundException.class, () -> service.list(SESSION, 0));

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.CASH_SESSION_NOT_FOUND);
        verifyNoInteractions(transactions);
    }

    private ListCashTransactionsService service() {
        return new ListCashTransactionsService(sessions, transactions, () -> BRANCH, Mappers.getMapper(CashMapper.class));
    }
}
