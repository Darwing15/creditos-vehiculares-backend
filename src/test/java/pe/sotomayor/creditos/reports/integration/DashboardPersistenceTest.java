package pe.sotomayor.creditos.reports.integration;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardPayment;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.MonthlySales;
import pe.sotomayor.creditos.reports.application.query.DashboardQuery;
import pe.sotomayor.creditos.security.domain.model.enumeration.SecurityPermission;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest(properties = "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Import(PostgresTestContainer.class)
@AutoConfigureMockMvc
@Transactional
class DashboardPersistenceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 11, 30);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DashboardQuery query;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    /**
     * Verifica la proyeccion autorizada y el limite mensual en hora de Lima.
     */
    @Test
    void shouldProjectOnlyBranchCreditsAndPaymentsUsingLimaMonthBoundaries() {

        /* Arrange */

        long branch = createBranch();
        long otherBranch = createBranch();
        long actorId = jdbc.queryForObject("select id from users where email = 'admin@example.invalid'", Long.class);
        long overdue = createInstallment(branch, actorId, "PEN", "IN_ARREARS",
                "2026-11-01T04:59:59Z", DATE.minusDays(2), 4700);
        long paid = createInstallment(branch, actorId, "USD", "PAID_OFF",
                "2026-11-01T05:00:00Z", DATE.minusDays(3), 0);
        createInstallment(branch, actorId, "PEN", "ACTIVE", "2026-05-01T05:00:00Z", DATE, 5000);
        long removed = createInstallment(branch, actorId, "PEN", "ACTIVE",
                "2026-10-01T05:00:00Z", DATE.minusDays(7), 5000);
        jdbc.update("update installments set is_deleted = true, deleted_at = now() where id = ?", removed);
        jdbc.update("""
                update credits set is_deleted = true, deleted_at = now()
                where id = (select credit_id from installments where id = ?)
                """, removed);
        long other = createInstallment(otherBranch, actorId, "PEN", "ACTIVE",
                "2026-10-01T05:00:00Z", DATE.minusDays(1), 4900);

        var octPayment = recordPayment(overdue, actorId, "PEN", "2026-11-01T04:59:59Z", 100);
        var novPen = recordPayment(overdue, actorId, "PEN", "2026-11-01T05:00:00Z", 200);
        var novUsd = recordPayment(paid, actorId, "USD", "2026-11-01T05:00:00Z", 5000);
        recordPayment(other, actorId, "PEN", "2026-11-30T16:00:00Z", 100);

        /* Act */

        var credits = query.credits(List.of(branch), DATE, LIMA);
        var collections = query.collections(List.of(branch), DATE, LIMA);
        var page = query.payments(List.of(branch), 1, 1);
        long totalPayments = query.countPayments(List.of(branch));

        /* Assert */

        assertThat(credits.activeCredits()).isEqualTo(2);
        assertThat(credits.totalSales()).isEqualTo(3);
        assertThat(credits.monthlySales()).hasSize(6)
                .extracting(MonthlySales::month)
                .containsExactly(DATE.withDayOfMonth(1).minusMonths(5), LocalDate.of(2026, 7, 1),
                        LocalDate.of(2026, 8, 1), LocalDate.of(2026, 9, 1),
                        LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1));
        assertThat(credits.monthlySales().getFirst().pen()).isZero();
        assertThat(credits.monthlySales().get(4).pen()).isEqualByComparingTo("6500.00");
        assertThat(credits.monthlySales().getLast().usd()).isEqualByComparingTo("6500.00");
        assertThat(credits.monthlySales().getLast().pen()).isZero();
        assertThat(collections.overdueInstallments()).isEqualTo(1);
        assertThat(collections.monthlyIncome()).satisfiesExactly(
                row -> {
                    assertThat(row.currency()).isEqualTo(FinancingCurrency.PEN);
                    assertThat(row.amount()).isEqualByComparingTo("200.00");
                },
                row -> {
                    assertThat(row.currency()).isEqualTo(FinancingCurrency.USD);
                    assertThat(row.amount()).isEqualByComparingTo("5000.00");
                });
        assertThat(collections.recentPayments()).extracting(DashboardPayment::code)
                .containsExactly(novUsd, novPen, octPayment);
        assertThat(page).singleElement().satisfies(row -> {
            assertThat(row.code()).isEqualTo(novPen);
            assertThat(row.customerName()).isEqualTo("CLIENTE DE PRUEBA");
            assertThat(row.paidAt().toInstant()).isEqualTo(OffsetDateTime.parse("2026-11-01T05:00:00Z").toInstant());
        });
        assertThat(totalPayments).isEqualTo(3);
    }

    /**
     * Devuelve indicadores en cero para una sola sede sin movimientos.
     */
    @Test
    void shouldReturnZeroesAndEmptyPaymentsWhenTheBranchHasNoOperations() {

        /* Arrange */

        long branch = createBranch();

        /* Act */

        var credits = query.credits(List.of(branch), DATE, LIMA);
        var collections = query.collections(List.of(branch), DATE, LIMA);
        var payments = query.payments(List.of(branch), 20, 0);

        /* Assert */

        assertThat(credits.activeCredits()).isZero();
        assertThat(credits.totalSales()).isZero();
        assertThat(credits.monthlySales()).hasSize(6)
                .allSatisfy(month -> {
                    assertThat(month.pen()).isZero();
                    assertThat(month.usd()).isZero();
                });
        assertThat(collections.overdueInstallments()).isZero();
        assertThat(collections.monthlyIncome()).isEmpty();
        assertThat(collections.recentPayments()).isEmpty();
        assertThat(payments).isEmpty();
    }

    private long createBranch() {
        return jdbc.queryForObject("""
                insert into branches(code, name, address)
                values (?, 'Sucursal de prueba', 'Calle de prueba') returning id
                """, Long.class, UUID.randomUUID().toString().substring(0, 12));
    }

    private long createInstallment(long branch, long actor, String currency, String status,
                                   String signedAt, LocalDate dueDate, int balance) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long customer = jdbc.queryForObject("""
                insert into customers(customer_code, full_name, document_type, document_number, branch_id)
                values (gen_random_uuid(), 'CLIENTE DE PRUEBA', 'CE', ?, ?) returning id
                """, Long.class, suffix, branch);
        long vehicle = jdbc.queryForObject("""
                insert into vehicles(vehicle_code, vehicle_type, brand, model, manufacturing_year, color,
                                     chassis_number, engine_number, reference_price, branch_id, status)
                values (gen_random_uuid(), 'MOTO', 'MARCA', 'MODELO', 2025, 'ROJO', ?, ?, 6500, ?, 'SOLD') returning id
                """, Long.class, "CH" + suffix, "EN" + suffix, branch);
        long application = jdbc.queryForObject("""
                insert into credit_applications(application_code, application_number, currency, vehicle_price,
                    down_payment, financed_amount, compensatory_interest_rate, installment_count,
                    customer_id, vehicle_id, branch_id, status, resolved_at, resolved_by)
                values (gen_random_uuid(), ?, ?, 6500, 1500, 5000, 0, 1, ?, ?, ?, 'APPROVED', now(), ?)
                returning id
                """, Long.class, "SOL-" + suffix, currency, customer, vehicle, branch, actor);
        long credit = jdbc.queryForObject("""
                        insert into credits(credit_code, credit_number, credit_application_id, currency, vehicle_price,
                            down_payment, financed_amount, compensatory_interest_rate, moratory_interest_rate,
                            installment_count, contract_signed_at, customer_id, vehicle_id, branch_id, status)
                        values (gen_random_uuid(), ?, ?, ?, 6500, 1500, 5000, 0, 0, 1, ?, ?, ?, ?, CAST(? AS credit_status))
                        returning id
                        """, Long.class, "CRE-" + suffix, application, currency, OffsetDateTime.parse(signedAt),
                customer, vehicle, branch, status);
        return jdbc.queryForObject("""
                insert into installments(installment_number, due_date, principal_amount,
                    compensatory_interest_amount, amount, outstanding_principal, balance, credit_id)
                values (1, ?, 5000, 0, 5000, 5000, ?, ?) returning id
                """, Long.class, dueDate, balance, credit);
    }

    private UUID recordPayment(long installment, long actor, String currency, String paidAt, int amount) {
        var code = UUID.randomUUID();
        jdbc.update("""
                insert into payments(code, installment_id, request_id, amount, balance_after, currency,
                    method, reference, paid_at, received_by)
                values (?, ?, gen_random_uuid(), ?, 0, ?, 'TRANSFER', 'OPERACION-PRUEBA', ?, ?)
                """, code, installment, BigDecimal.valueOf(amount), currency, OffsetDateTime.parse(paidAt), actor);
        return code;
    }

    /**
     * Impide ampliar la sesion manipulando el resumen o el historial.
     */
    @Test
    @WithMockUser(authorities = {"payments:read", "credit-applications:read"})
    void shouldDenyExplicitSelectionWithoutMultiBranchPermission() throws Exception {
        /* Arrange */
        var summary = get("/api/dashboard").param("branch", "ALL");
        var history = get("/api/dashboard/payments").param("branch", Long.toString(createBranch()));

        /* Act */
        var first = mvc.perform(summary).andReturn().getResponse();
        var second = mvc.perform(history).andReturn().getResponse();

        /* Assert */
        assertThat(first.getStatus()).isEqualTo(403);
        assertThat(second.getStatus()).isEqualTo(403);
    }

    /**
     * Verifica el consolidado, la seleccion de una sede y la exclusion de sedes eliminadas.
     */
    @Test
    @WithMockUser(authorities = {"payments:read", "dashboard:all-branches"})
    void shouldConsolidateOnlyVisibleBranchesAndAuthorizedMetrics() throws Exception {
        /* Arrange */
        long actor = jdbc.queryForObject("select id from users where email='admin@example.invalid'", Long.class);
        long central = createBranch();
        long inactive = createBranch();
        long deleted = createBranch();
        for (long branch : List.of(central, inactive, deleted)) {
            var id = createInstallment(branch, actor, "PEN", "ACTIVE", "2026-11-01T05:00:00Z", DATE, 4900);
            recordPayment(id, actor, "PEN", "2026-11-30T16:00:00Z", 100);
        }
        jdbc.update("update branches set name='HISTÓRICA', is_active=false where id=?", inactive);
        jdbc.update("update branches set is_deleted=true, is_active=false, deleted_at=now() where id=?", deleted);

        /* Act */
        var options = mvc.perform(get("/api/dashboard/branches")).andReturn().getResponse();
        var all = mvc.perform(get("/api/dashboard").param("branch", "ALL")).andReturn().getResponse();
        var one = mvc.perform(get("/api/dashboard/payments").param("branch", String.valueOf(inactive)))
                .andReturn().getResponse();
        var denied = mvc.perform(get("/api/dashboard").param("branch", String.valueOf(deleted)))
                .andReturn().getResponse();
        var both = query.credits(List.of(central, inactive), DATE, LIMA);

        /* Assert */
        assertThat(options.getStatus()).isEqualTo(200);
        var names = json.readTree(options.getContentAsByteArray());
        assertThat(names.findValuesAsText("id")).contains(String.valueOf(inactive)).doesNotContain(String.valueOf(deleted));
        assertThat(names.findValues("address")).isEmpty();
        assertThat(all.getStatus()).isEqualTo(200);
        var response = json.readTree(all.getContentAsByteArray());
        assertThat(response.path("credit").isNull()).isTrue();
        assertThat(response.at("/collections/recentPayments").size()).isEqualTo(2);
        assertThat(one.getStatus()).isEqualTo(200);
        var payments = json.readTree(one.getContentAsByteArray());
        assertThat(payments.path("totalElements").asLong()).isEqualTo(1);
        assertThat(payments.at("/items/0/branchName").asText()).isEqualTo("HISTÓRICA");
        assertThat(denied.getStatus()).isEqualTo(404);
        assertThat(both.totalSales()).isEqualTo(2);
        assertThat(both.monthlySales().getLast().pen()).isEqualByComparingTo("13000");
    }

    /**
     * Comprueba que el ADMIN de prueba tenga el catalogo completo y sea el unico
     * rol inicial con acceso multisede en una base nueva.
     */
    @Test
    void shouldGrantAllPermissionsOnlyToAdminInTestFixture() {
        /* Arrange */
        var expected = SecurityPermission.authorities();
        var adminSql = """
                SELECT p.permission FROM role_permissions p JOIN roles r ON r.id = p.role_id
                WHERE r.name = 'ADMIN'
                """;
        var multiBranchSql = """
                SELECT r.name FROM roles r JOIN role_permissions p ON p.role_id = r.id
                WHERE p.permission = 'dashboard:all-branches'
                """;

        /* Act */
        var adminPermissions = jdbc.queryForList(adminSql, String.class);
        var multiBranchRoles = jdbc.queryForList(multiBranchSql, String.class);

        /* Assert */
        assertThat(adminPermissions).containsExactlyInAnyOrderElementsOf(expected);
        assertThat(multiBranchRoles).containsExactly("ADMIN");
    }
}
