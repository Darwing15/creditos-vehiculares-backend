package pe.sotomayor.creditos.credit.integration;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.security.infrastructure.security.model.SecurityPrincipal;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest(properties = "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureMockMvc
@Import(PostgresTestContainer.class)
@Transactional
class BillingDraftPersistenceTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private UUID creditCode;
    private long creditId;
    private long actor;
    private long branch;
    private long customer;

    @BeforeEach
    void seed() {
        actor = jdbc.queryForObject("SELECT id FROM users WHERE email = 'admin@example.invalid'", Long.class);
        branch = jdbc.queryForObject("SELECT id FROM branches WHERE code = 'CENT'", Long.class);
        customer = jdbc.queryForObject("""
                INSERT INTO customers(customer_code, full_name, document_type, document_number, branch_id)
                VALUES (gen_random_uuid(), 'CLIENTE DE PRUEBA', 'DNI', '19283746', ?) RETURNING id
                """, Long.class, branch);
        long vehicle = jdbc.queryForObject("""
                INSERT INTO vehicles(vehicle_code, vehicle_type, brand, model, manufacturing_year, color,
                                     chassis_number, engine_number, reference_price, branch_id, status)
                VALUES (gen_random_uuid(), 'MOTO', 'MARCA', 'MODELO', 2025, 'ROJO', 'CH-DRAFT', 'EN-DRAFT', 7500, ?, 'SOLD')
                RETURNING id
                """, Long.class, branch);
        long application = jdbc.queryForObject("""
                INSERT INTO credit_applications(application_code, application_number, currency, vehicle_price, down_payment,
                            financed_amount, compensatory_interest_rate, installment_count, customer_id, vehicle_id,
                            branch_id, status, resolved_at, resolved_by)
                VALUES (gen_random_uuid(), 'SOL-DRAFT', 'PEN', 7500, 1000, 6500, 1.7, 10, ?, ?, ?, 'APPROVED', now(), ?)
                RETURNING id
                """, Long.class, customer, vehicle, branch, actor);
        creditCode = UUID.randomUUID();
        creditId = jdbc.queryForObject("""
                INSERT INTO credits(credit_code, credit_number, currency, vehicle_price, down_payment,
                                    financed_amount, compensatory_interest_rate, moratory_interest_rate,
                                    installment_count, contract_signed_at, credit_application_id,
                                    customer_id, vehicle_id, branch_id)
                VALUES (?, 'CR-DRAFT', 'PEN', 7500, 1000, 6500, 1.7, 1, 10, now(), ?, ?, ?, ?)
                RETURNING id
                """, Long.class, creditCode, application, customer, vehicle, branch);
    }

    @Test
    void shouldRestoreInvoiceAndKeepHistoryWhenDraftIsRevised() throws Exception {

        /* Arrange */

        var operator = authenticated(branch, true);
        var reader = authenticated(branch, false);
        var initial = invoice("COMPRADOR ORIGINAL S.A.C.", null);
        var updated = invoice("COMPRADOR REVISADO S.A.C.", 1);

        /* Act */

        var before = mvc.perform(get(path() + "/billing-preview").with(reader)).andReturn().getResponse();
        var first = mvc.perform(put(path() + "/billing-draft").with(operator)
                        .contentType(APPLICATION_JSON).content(initial)).andReturn().getResponse();
        var stale = mvc.perform(put(path() + "/billing-draft").with(operator)
                        .contentType(APPLICATION_JSON).content(initial)).andReturn().getResponse();
        var second = mvc.perform(put(path() + "/billing-draft").with(operator)
                        .contentType(APPLICATION_JSON).content(updated)).andReturn().getResponse();
        var reopened = mvc.perform(get(path() + "/billing-preview").with(reader)).andReturn().getResponse();

        /* Assert */

        assertThat(before.getStatus()).isEqualTo(200);
        assertThat(json.readTree(before.getContentAsByteArray()).path("draft").isNull()).isTrue();
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(stale.getStatus()).isEqualTo(409);
        assertThat(second.getStatus()).isEqualTo(200);
        assertThat(reopened.getStatus()).isEqualTo(200);
        var draft = json.readTree(reopened.getContentAsByteArray()).path("draft");
        assertThat(draft).isEqualTo(json.readTree(second.getContentAsByteArray()));
        assertThat(draft.path("type").asText()).isEqualTo("FACTURA");
        assertThat(draft.path("buyerDocumentNumber").asText()).isEqualTo("20999999999");
        assertThat(draft.path("buyerName").asText()).isEqualTo("COMPRADOR REVISADO S.A.C.");
        assertThat(draft.path("version").asInt()).isEqualTo(2);
        assertThat(jdbc.queryForList("""
                SELECT buyer_name FROM credit_billing_drafts WHERE credit_id = ? ORDER BY version
                """, String.class, creditId)).containsExactly("COMPRADOR ORIGINAL S.A.C.", "COMPRADOR REVISADO S.A.C.");
        assertThat(jdbc.queryForList("""
                SELECT saved_by FROM credit_billing_drafts WHERE credit_id = ? ORDER BY version
                """, Long.class, creditId)).containsExactly(actor, actor);
    }

    @Test
    void shouldKeepCustomerSnapshotWhenReceiptDraftIsReopened() throws Exception {

        /* Arrange */

        var operator = authenticated(branch, true);
        var reader = authenticated(branch, false);
        long otherBranch = jdbc.queryForObject("SELECT id FROM branches WHERE code = 'TINGO'", Long.class);
        var other = authenticated(otherBranch, true);
        String receipt = """
                {"type":"BOLETA"}
                """;

        /* Act */

        var stored = mvc.perform(put(path() + "/billing-draft").with(operator)
                        .contentType(APPLICATION_JSON).content(receipt)).andReturn().getResponse();
        jdbc.update("UPDATE customers SET full_name = ? WHERE id = ?", "CLIENTE EDITADO", customer);
        var reopened = mvc.perform(get(path() + "/billing-preview").with(reader)).andReturn().getResponse();
        var hidden = mvc.perform(get(path() + "/billing-preview").with(other)).andReturn().getResponse();

        /* Assert */

        assertThat(stored.getStatus()).isEqualTo(200);
        assertThat(reopened.getStatus()).isEqualTo(200);
        assertThat(hidden.getStatus()).isEqualTo(404);
        var draft = json.readTree(reopened.getContentAsByteArray()).path("draft");
        assertThat(draft.path("type").asText()).isEqualTo("BOLETA");
        assertThat(draft.path("buyerDocumentType").asText()).isEqualTo("DNI");
        assertThat(draft.path("buyerDocumentNumber").asText()).isEqualTo("19283746");
        assertThat(draft.path("buyerName").asText()).isEqualTo("CLIENTE DE PRUEBA");
    }

    private String path() {
        return "/api/credits/" + creditCode;
    }

    private RequestPostProcessor authenticated(long branchId, boolean canSave) {
        var authorities = AuthorityUtils.createAuthorityList("credit-applications:read", "customers:read", "vehicles:read");
        if (canSave)
            authorities.addAll(AuthorityUtils.createAuthorityList("credit-applications:resolve"));
        return user(new SecurityPrincipal(actor, 0L, "OPERADORA", "admin@example.invalid",
                "hash", 1L, "ADMIN", branchId, "CENTRAL", true, authorities));
    }

    private static String invoice(String buyerName, Integer expectedVersion) {
        return """
                {"type":"FACTURA","buyerRuc":"20999999999","buyerName":"%s","expectedVersion":%s}
                """.formatted(buyerName, expectedVersion);
    }
}
