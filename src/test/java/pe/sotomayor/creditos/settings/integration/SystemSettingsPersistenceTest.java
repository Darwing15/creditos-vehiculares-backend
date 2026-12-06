package pe.sotomayor.creditos.settings.integration;

import com.fasterxml.jackson.databind.ObjectMapper;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest(properties = {
        "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.identity-lookup.enabled=true",
        "app.identity-lookup.token=synthetic-test-token"
})
@AutoConfigureMockMvc
@Import(PostgresTestContainer.class)
@Transactional
class SystemSettingsPersistenceTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    @Test
    void shouldStoreNormalizedCompanyAndRejectAStaleEdit() throws Exception {

        /* Arrange */

        var admin = authenticated("settings:read", "settings:write");
        String edit = """
                {
                    "legalName":"  Empresa de prueba  ",
                    "taxId":"20123456789",
                    "fiscalAddress":" av. principal 12 ",
                    "version":0
                }
                """;

        /* Act */

        var saved = mvc.perform(put("/api/settings/company").with(admin)
                        .contentType(APPLICATION_JSON).content(edit))
                .andReturn().getResponse();

        var stale = mvc.perform(put("/api/settings/company").with(admin)
                        .contentType(APPLICATION_JSON).content(edit))
                .andReturn().getResponse();

        var loaded = mvc.perform(get("/api/settings/company").with(admin))
                .andReturn().getResponse();

        /* Assert */

        assertThat(saved.getStatus()).isEqualTo(200);
        assertThat(loaded.getContentAsString()).isEqualTo(saved.getContentAsString());
        var company = json.readTree(loaded.getContentAsString());
        assertThat(company.get("legalName").asText()).isEqualTo("EMPRESA DE PRUEBA");
        assertThat(company.get("fiscalAddress").asText()).isEqualTo("AV. PRINCIPAL 12");
        assertThat(company.get("version").asLong()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select updated_by from company_settings", Long.class))
                .isEqualTo(actorId());
        assertThat(stale.getStatus()).isEqualTo(409);
        assertThat(json.readTree(stale.getContentAsString()).get("errorCode").asText())
                .isEqualTo("CONCURRENT_MODIFICATION");
    }

    @Test
    void shouldEnforceUpdatedTermInNewSimulations() throws Exception {

        /* Arrange */

        var admin = authenticated("settings:write");
        var advisor = authenticated("credit-applications:create");
        String simulation = """
                {
                    "currency":"PEN",
                    "vehiclePrice":6500,
                    "downPayment":1500,
                    "installmentCount":6
                }
                """;

        /* Act */

        var saved = mvc.perform(put("/api/settings/credit-policy").with(admin)
                .contentType(APPLICATION_JSON).content("""
                        {"maxInstallments":5,"version":0}
                        """)).andReturn().getResponse();
        var limits = mvc.perform(get("/api/settings/credit-limits").with(advisor))
                .andReturn().getResponse();
        var rejected = mvc.perform(post("/api/credit-applications/simulations").with(advisor)
                        .contentType(APPLICATION_JSON).content(simulation))
                .andReturn().getResponse();

        /* Assert */

        assertThat(saved.getStatus()).isEqualTo(200);
        assertThat(json.readTree(saved.getContentAsString()).get("rateBands").size())
                .isEqualTo(7);
        assertThat(limits.getStatus()).isEqualTo(200);
        assertThat(json.readTree(limits.getContentAsString()).get("maxInstallments").asInt())
                .isEqualTo(5);
        assertThat(rejected.getStatus()).isEqualTo(400);
        assertThat(json.readTree(rejected.getContentAsString()).get("errorCode").asText())
                .isEqualTo("CREDIT_APPLICATION_INVALID_INSTALLMENT_COUNT");
    }

    @Test
    void shouldRequireAuthenticationAndExposeOnlyIntegrationStatus() throws Exception {

        /* Arrange */

        var reader = authenticated("settings:read");
        var unrelated = authenticated("customers:read");

        /* Act */

        var anonymousResponse = mvc.perform(get("/api/settings/integrations"))
                .andReturn().getResponse();
        var forbiddenResponse = mvc.perform(get("/api/settings/integrations").with(unrelated))
                .andReturn().getResponse();
        var state = mvc.perform(get("/api/settings/integrations").with(reader))
                .andReturn().getResponse();
        var write = mvc.perform(put("/api/settings/credit-policy").with(reader)
                .contentType(APPLICATION_JSON).content("""
                        {"maxInstallments":5,"version":0}
                        """)).andReturn().getResponse();

        /* Assert */

        assertThat(anonymousResponse.getStatus()).isEqualTo(401);
        assertThat(forbiddenResponse.getStatus()).isEqualTo(403);
        assertThat(state.getStatus()).isEqualTo(200);
        assertThat(json.readTree(state.getContentAsString())).isEqualTo(json.readTree("""
                {"factilizaEnabled":true}
                """));
        assertThat(write.getStatus()).isEqualTo(403);
    }

    private RequestPostProcessor authenticated(String... permissions) {
        return user(new SecurityPrincipal(
                actorId(),
                0L,
                "OPERADOR DE PRUEBA",
                "admin@example.invalid",
                "hash",
                1L,
                "ADMIN",
                1L,
                "CENTRAL",
                true,
                AuthorityUtils.createAuthorityList(permissions))
        );
    }

    private Long actorId() {
        return jdbc.queryForObject("select id from users where email = 'admin@example.invalid'", Long.class);
    }
}
