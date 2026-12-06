package pe.sotomayor.creditos.cash.domain.repository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.cash.domain.model.entity.CashTransaction;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;
import pe.sotomayor.creditos.shared.config.JpaAuditConfig;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostgresTestContainer.class, JpaAuditConfig.class})
class CashTransactionRepositoryTest {

    @Autowired
    private CashSessionRepository sessions;
    @Autowired
    private CashTransactionRepository transactions;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void shouldExcludeLogicallyDeletedMovementFromTotalsAndHistory() {

        /* Arrange */

        long branch = jdbc.queryForObject("SELECT id FROM branches WHERE code = 'CENT'", Long.class);
        long actor = jdbc.queryForObject("SELECT id FROM users WHERE email = 'admin@example.invalid'", Long.class);
        var openedAt = OffsetDateTime.parse("2026-11-17T15:00:00Z");
        long session = sessions.saveAndFlush(CashSession.open(branch, actor, UUID.randomUUID(),
                BigDecimal.TEN, openedAt)).getId();
        var income = transactions.saveAndFlush(CashTransaction.create(session, actor, UUID.randomUUID(),
                CashTransactionKind.INCOME, new BigDecimal("5.05"), "INGRESO", openedAt.plusMinutes(1)));
        var expense = transactions.saveAndFlush(CashTransaction.create(session, actor, UUID.randomUUID(),
                CashTransactionKind.EXPENSE, new BigDecimal("2.10"), "EGRESO", openedAt.plusMinutes(2)));
        jdbc.update("""
                INSERT INTO cash_movements (session_id, request_id, recorded_by, kind, amount, description,
                                            is_deleted, deleted_at)
                VALUES (?, gen_random_uuid(), ?, 'INCOME', 25.00, 'ELIMINADO', TRUE, CURRENT_TIMESTAMP)
                """, session, actor);

        /* Act */

        var totals = transactions.getTotals(session);
        var history = transactions.findRecentBySessionId(session, 26, 0);

        /* Assert */

        assertThat(history).extracting(CashTransaction::getId)
                .containsExactly(expense.getId(), income.getId());
        assertThat(totals.income()).isEqualByComparingTo("5.05");
        assertThat(totals.expense()).isEqualByComparingTo("2.10");
        assertThat(totals.movementCount()).isEqualTo(2);
    }
}
