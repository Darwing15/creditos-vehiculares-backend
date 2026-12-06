package pe.sotomayor.creditos.cash.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.cash.application.dto.response.CashSessionResponse;
import pe.sotomayor.creditos.cash.application.mapper.CashMapper;
import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals;
import pe.sotomayor.creditos.cash.domain.repository.CashSessionRepository;
import pe.sotomayor.creditos.cash.domain.repository.CashTransactionRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListCashSessionsServiceTest {

    private static final long BRANCH = 8;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-17T15:00:00Z");

    @Mock
    private CashSessionRepository sessions;
    @Mock
    private CashTransactionRepository transactions;

    @Test
    void shouldReturnTotalsForEachSessionWhenSomeHaveNoMovements() {

        /* Arrange */

        var recent = session(2L, "50.00");
        var previous = session(1L, "10.00");
        var totals = new CashTotals(1L, new BigDecimal("3.25"), BigDecimal.ONE, 2);
        previous.close(3L, UUID.randomUUID(), new BigDecimal("12.50"), 2, totals, NOW);
        when(sessions.findTop20ByBranchIdOrderByIdDesc(BRANCH)).thenReturn(List.of(recent, previous));
        when(transactions.findTotalsBySessionIds(List.of(2L, 1L))).thenReturn(List.of(totals));

        /* Act */

        var result = service().list();

        /* Assert */

        assertThat(result).extracting(CashSessionResponse::id).containsExactly(2L, 1L);
        assertThat(result.getFirst().expectedAmount()).isEqualByComparingTo("50.00");
        assertThat(result.getFirst().difference()).isNull();
        assertThat(result.getLast().expectedAmount()).isEqualByComparingTo("12.25");
        assertThat(result.getLast().difference()).isEqualByComparingTo("0.25");
        assertThat(result.getLast().movementCount()).isEqualTo(2L);
    }

    @Test
    void shouldSkipTotalsQueryWhenBranchHasNoSessions() {

        /* Arrange */

        when(sessions.findTop20ByBranchIdOrderByIdDesc(BRANCH)).thenReturn(List.of());

        /* Act */

        var result = service().list();

        /* Assert */

        assertThat(result).isEmpty();
        verifyNoInteractions(transactions);
    }

    private CashSession session(long id, String opening) {
        var session = CashSession.open(BRANCH, 3L, UUID.randomUUID(), new BigDecimal(opening), NOW.minusHours(2));
        session.setId(id);
        return session;
    }

    private ListCashSessionsService service() {
        return new ListCashSessionsService(sessions, transactions, () -> BRANCH, Mappers.getMapper(CashMapper.class));
    }
}
