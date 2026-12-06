package pe.sotomayor.creditos.reports.integration;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.reports.application.model.OperationalReport;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery.Filter;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Import(PostgresTestContainer.class)
@Transactional
class OperationalReportPersistenceTest {

    private static final LocalDate CUTOFF = LocalDate.of(2026, 11, 19);
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-11-01T05:00:00Z");
    private static final OffsetDateTime END_EXCLUSIVE = OffsetDateTime.parse("2026-11-20T05:00:00Z");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private OperationalReportQuery query;

    @Test
    void placementsUseTheContractDateAndIncludeInterestAndOriginalCurrency() {

        /* Arrange */

        long branch = branch("Central");
        long other = branch("Otra sucursal");
        createCredit(branch, "PEN", START.minusSeconds(1));
        createCredit(branch, "PEN", END_EXCLUSIVE);
        createCredit(other, "PEN", START);
        long included = createCredit(branch, "USD", START);
        installment(included, 1, CUTOFF, "5300.00");
        var filter = new Filter(branch, START, END_EXCLUSIVE, CUTOFF);

        /* Act */

        var rows = query.list(OperationalReport.PLACEMENTS, filter, 20, 0);
        long total = query.count(OperationalReport.PLACEMENTS, filter);

        /* Assert */

        assertThat(total).isEqualTo(1);
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.subList(0, 2)).containsExactly("2026-11-01", "Central");
            assertThat(row.subList(3, 8)).containsExactly(
                    "María Muñoz", "Marca Modelo", "USD", new BigDecimal("5000.00"), new BigDecimal("300.00"));
        });
    }

    @Test
    void arrearsReconstructsTheCutoffAndGroupsOnlyOverdueBalancesByBand() {

        /* Arrange */

        long branch = branch("Central");
        long other = branch("Otra sucursal");
        long credit = createCredit(branch, "PEN", START.minusMonths(5));
        long foreignCredit = createCredit(other, "USD", START.minusMonths(5));
        long i91 = installment(credit, 1, CUTOFF.minusDays(91), "0.00");
        long i30 = installment(credit, 2, CUTOFF.minusDays(30), "150.00");
        installment(credit, 3, CUTOFF.minusDays(25), "210.00");
        installment(credit, 4, CUTOFF, "5300.00");
        installment(foreignCredit, 1, CUTOFF.minusDays(10), "5300.00");
        payment(i91, "400.00", END_EXCLUSIVE);
        payment(i30, "200.00", END_EXCLUSIVE.minusSeconds(1));
        var filter = new Filter(branch, null, END_EXCLUSIVE, CUTOFF);

        /* Act */

        var rows = query.list(OperationalReport.ARREARS, filter, 20, 0);
        long total = query.count(OperationalReport.ARREARS, filter);

        /* Assert */

        assertThat(total).isEqualTo(2);
        assertThat(rows).extracting(row -> row.subList(3, 8)).containsExactly(
                List.of("91+", 1L, 91L, "PEN", new BigDecimal("400.00")),
                List.of("1-30", 2L, 30L, "PEN", new BigDecimal("360.00")));
    }

    @Test
    void advisorsCountsOnlySubmissionsFromThePeriodAndApprovalsRecordedByTheCutoff() {

        /* Arrange */

        long branch = branch("Central");
        long other = branch("Otra sucursal");
        long actor = actor();
        application(branch, "PEN", actor, START, END_EXCLUSIVE.minusSeconds(1));
        application(branch, "PEN", actor, START, END_EXCLUSIVE);
        application(branch, "USD", actor, START, null);
        application(branch, "PEN", actor, START.minusSeconds(1), START);
        application(branch, "PEN", null, START, null);
        application(other, "PEN", actor, START, START);
        var filter = new Filter(branch, START, END_EXCLUSIVE, CUTOFF);

        /* Act */

        var rows = query.list(OperationalReport.ADVISORS, filter, 20, 0);
        var secondPage = query.list(OperationalReport.ADVISORS, filter, 1, 1);
        long total = query.count(OperationalReport.ADVISORS, filter);

        /* Assert */

        assertThat(total).isEqualTo(2);
        assertThat(rows).containsExactly(
                List.of("Central", "ADMIN DE PRUEBA", 3L, 1L, new BigDecimal("33.33")),
                List.of("Central", "Sin asesor registrado", 1L, 0L, new BigDecimal("0.00")));
        assertThat(secondPage).containsExactly(rows.getLast());
    }

    private long branch(String name) {
        return jdbc.queryForObject("""
                INSERT INTO branches(code, name, address)
                VALUES (?, ?, 'Calle de prueba') RETURNING id
                """, Long.class, suffix(), name);
    }

    private long actor() {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = 'admin@example.invalid'", Long.class);
    }

    private long application(long branch, String currency, Long creator, OffsetDateTime created, OffsetDateTime resolved) {
        String suffix = suffix();
        long customer = jdbc.queryForObject("""
                INSERT INTO customers(customer_code, full_name, document_type, document_number, branch_id)
                VALUES (gen_random_uuid(), 'María Muñoz', 'CE', ?, ?) RETURNING id
                """, Long.class, suffix, branch);
        long vehicle = jdbc.queryForObject("""
                INSERT INTO vehicles(vehicle_code, vehicle_type, brand, model, manufacturing_year, color,
                                     chassis_number, engine_number, reference_price, branch_id, status)
                VALUES (gen_random_uuid(), 'MOTO', 'Marca', 'Modelo', 2025, 'ROJO', ?, ?, 6500, ?, 'SOLD') RETURNING id
                """, Long.class, "CH" + suffix, "EN" + suffix, branch);
        return jdbc.queryForObject("""
                        INSERT INTO credit_applications(application_code, application_number, currency, vehicle_price,
                            down_payment, financed_amount, compensatory_interest_rate, installment_count,
                            customer_id, vehicle_id, branch_id, status, resolved_at, resolved_by, created_at, created_by)
                        VALUES (gen_random_uuid(), ?, ?, 6500, 1500, 5000, 0, 4, ?, ?, ?,
                                CAST(? AS credit_application_status), ?, ?, ?, ?) RETURNING id
                        """, Long.class, "SOL-" + suffix, currency, customer, vehicle, branch,
                resolved == null ? "PENDING" : "APPROVED", resolved, resolved == null ? null : actor(), created, creator);
    }

    private long createCredit(long branch, String currency, OffsetDateTime signed) {
        long app = application(branch, currency, actor(), signed.minusMinutes(10), signed.minusMinutes(5));
        return jdbc.queryForObject("""
                INSERT INTO credits(credit_code, credit_number, credit_application_id, currency, vehicle_price,
                    down_payment, financed_amount, compensatory_interest_rate, moratory_interest_rate,
                    installment_count, contract_signed_at, customer_id, vehicle_id, branch_id, status)
                SELECT gen_random_uuid(), ?, id, currency, vehicle_price, down_payment, financed_amount, 0, 0,
                       installment_count, ?, customer_id, vehicle_id, branch_id, 'ACTIVE'
                FROM credit_applications WHERE id = ? RETURNING id
                """, Long.class, "CRE-" + suffix(), signed, app);
    }

    private long installment(long credit, int number, LocalDate dueDate, String balance) {
        return jdbc.queryForObject("""
                INSERT INTO installments(installment_number, due_date, principal_amount, compensatory_interest_amount,
                                         amount, outstanding_principal, balance, credit_id)
                VALUES (?, ?, 5000, 300, 5300, 5000, ?, ?) RETURNING id
                """, Long.class, number, dueDate, new BigDecimal(balance), credit);
    }

    private void payment(long installment, String amount, OffsetDateTime paidAt) {
        jdbc.update("""
                INSERT INTO payments(code, installment_id, request_id, amount, balance_after, currency,
                                     method, reference, paid_at, received_by)
                VALUES (gen_random_uuid(), ?, gen_random_uuid(), ?, 0, 'PEN', 'TRANSFER', 'OPERACION', ?, ?)
                """, installment, new BigDecimal(amount), paidAt, actor());
    }

    private String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
