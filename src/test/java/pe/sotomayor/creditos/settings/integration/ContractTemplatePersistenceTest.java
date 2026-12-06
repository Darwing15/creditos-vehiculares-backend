package pe.sotomayor.creditos.settings.integration;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.security.infrastructure.security.model.SecurityPrincipal;
import pe.sotomayor.creditos.settings.application.port.ContractTemplatePreview;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import static pe.sotomayor.creditos.settings.domain.model.ContractTemplateType.DEBT_RECOGNITION;
import static pe.sotomayor.creditos.settings.domain.model.ContractTemplateType.VEHICLE_USE_ASSIGNMENT;

@SpringBootTest(properties =
        "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureMockMvc
@Import(PostgresTestContainer.class)
@Transactional
class ContractTemplatePersistenceTest {

    private static final String DEBT = "/api/settings/contract-templates/DEBT_RECOGNITION";
    private static final String ASSIGNMENT = "/api/settings/contract-templates/VEHICLE_USE_ASSIGNMENT";
    private static final String DOCX_MIME =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private ContractTemplatePreview renderer;

    @Test
    void shouldKeepTheOriginalAndSampleWhenUploadingVersionsInSeparateSeries() throws Exception {
        /* Arrange */
        var admin = authenticated("settings:read", "settings:write");
        byte[] document = {1, 2, 3};
        byte[] pdf = "%PDF-1.7 sample".getBytes(StandardCharsets.US_ASCII);
        when(renderer.render(DEBT_RECOGNITION, document)).thenReturn(pdf);
        when(renderer.render(VEHICLE_USE_ASSIGNMENT, document)).thenReturn(pdf);

        /* Act */
        var firstDebt = upload(DEBT, admin, "deuda.docx", document);
        var secondDebt = upload(DEBT, admin, "deuda-revision.docx", document);
        var firstAssignment = upload(ASSIGNMENT, admin, "cesion.docx", document);
        var preview = mvc.perform(get(DEBT + "/1/preview").with(admin)).andReturn().getResponse();

        /* Assert */
        assertThat(firstDebt.getStatus()).isEqualTo(201);
        assertThat(secondDebt.getStatus()).isEqualTo(201);
        assertThat(firstAssignment.getStatus()).isEqualTo(201);
        assertThat(json.readTree(firstDebt.getContentAsString()).get("version").asInt()).isEqualTo(1);
        assertThat(json.readTree(secondDebt.getContentAsString()).get("version").asInt()).isEqualTo(2);
        assertThat(json.readTree(firstAssignment.getContentAsString()).get("version").asInt()).isEqualTo(1);
        assertThat(preview.getStatus()).isEqualTo(200);
        assertThat(preview.getContentType()).isEqualTo("application/pdf");
        assertThat(preview.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(preview.getContentAsByteArray()).isEqualTo(pdf);
        assertThat(jdbc.queryForObject("""
                        SELECT docx FROM contract_template_versions
                        WHERE template_type = 'DEBT_RECOGNITION' AND version = 1
                        """, byte[].class)).isEqualTo(document);
    }

    @Test
    void shouldReplaceTheActiveVersionWhenTheExpectedVersionMatches() throws Exception {
        /* Arrange */
        var admin = authenticated("settings:read", "settings:write");
        byte[] document = {1};
        when(renderer.render(DEBT_RECOGNITION, document)).thenReturn(new byte[]{2});
        upload(DEBT, admin, "primera.docx", document);
        upload(DEBT, admin, "segunda.docx", document);
        activate(DEBT, 1, 0, admin);

        /* Act */
        var stale = activate(DEBT, 2, 0, admin);
        var switched = activate(DEBT, 2, 1, admin);
        var retry = activate(DEBT, 2, 1, admin);
        var list = mvc.perform(get(DEBT).with(admin)).andReturn().getResponse();

        /* Assert */
        assertThat(stale.getStatus()).isEqualTo(409);
        assertThat(switched.getStatus()).isEqualTo(200);
        assertThat(retry.getContentAsString()).isEqualTo(switched.getContentAsString());
        var versions = json.readTree(list.getContentAsString());
        assertThat(versions.get(0).get("active").asBoolean()).isTrue();
        assertThat(versions.get(0).get("activatedBy").asLong()).isEqualTo(actorId());
        assertThat(versions.get(1).get("active").asBoolean()).isFalse();
        assertThat(versions.get(1).get("activatedAt").isTextual()).isTrue();
    }

    @Test
    void shouldRequireSettingsPermissionsWhenReadingOrWritingTemplates() throws Exception {
        /* Arrange */
        var reader = authenticated("settings:read");
        var other = authenticated("credit-applications:read");

        /* Act */
        var deniedList = mvc.perform(get(DEBT).with(other)).andReturn().getResponse();
        var allowedList = mvc.perform(get(DEBT).with(reader)).andReturn().getResponse();
        var deniedUpload = upload(DEBT, reader, "deuda.docx", new byte[]{1});
        var deniedActivation = activate(DEBT, 1, 0, reader);

        /* Assert */
        assertThat(deniedList.getStatus()).isEqualTo(403);
        assertThat(allowedList.getStatus()).isEqualTo(200);
        assertThat(deniedUpload.getStatus()).isEqualTo(403);
        assertThat(deniedActivation.getStatus()).isEqualTo(403);
    }

    private MockHttpServletResponse upload(String route, RequestPostProcessor user, String name, byte[] content)
            throws Exception {
        var file = new MockMultipartFile("file", name, DOCX_MIME, content);
        return mvc.perform(multipart(route).file(file).with(user)).andReturn().getResponse();
    }

    private MockHttpServletResponse activate(String route, int version, int expected, RequestPostProcessor user)
            throws Exception {
        return mvc.perform(put(route + "/{version}/activation", version).with(user)
                        .contentType(APPLICATION_JSON).content("""
                                {"expectedActiveVersion":%d}
                                """.formatted(expected)))
                .andReturn().getResponse();
    }

    private RequestPostProcessor authenticated(String... permissions) {
        return user(new SecurityPrincipal(actorId(), 0L, "OPERADOR DE PRUEBA", "admin@example.invalid",
                "hash", 1L, "ADMIN", 1L, "CENTRAL", true, AuthorityUtils.createAuthorityList(permissions)));
    }

    private Long actorId() {
        return jdbc.queryForObject("select id from users where email = 'admin@example.invalid'", Long.class);
    }
}
