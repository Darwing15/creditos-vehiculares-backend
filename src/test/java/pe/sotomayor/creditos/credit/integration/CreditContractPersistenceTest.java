package pe.sotomayor.creditos.credit.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.application.dto.contract.PrepareContractsRequest;
import pe.sotomayor.creditos.security.infrastructure.security.model.SecurityPrincipal;
import pe.sotomayor.creditos.settings.application.port.ContractTemplatePdf;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@AutoConfigureMockMvc
@Import(PostgresTestContainer.class)
@Transactional
class CreditContractPersistenceTest {
    private static final String DEBT = "DEBT_RECOGNITION";
    private static final String ASSIGNMENT = "VEHICLE_USE_ASSIGNMENT";
    private static final LocalDate SIGNING = LocalDate.of(2025, 1, 18);
    private static final LocalDate FIRST_DUE = LocalDate.of(2025, 2, 15);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private ContractTemplatePdf renderer;

    private UUID applicationCode;
    private long applicationId;
    private long actor;
    private long branch;

    @BeforeEach
    void seed() {
        actor = jdbc.queryForObject("SELECT id FROM users WHERE email = 'admin@example.invalid'", Long.class);
        branch = jdbc.queryForObject("SELECT id FROM branches WHERE code = 'CENT'", Long.class);
        applicationCode = UUID.randomUUID();
        long customer = jdbc.queryForObject("""
                INSERT INTO customers(customer_code, full_name, document_type, document_number, address, branch_id, is_active)
                VALUES(gen_random_uuid(), 'CLIENTA DE PRUEBA', 'DNI', '19283746', 'JR. PRUEBA 120', ?, true) RETURNING id
                """, Long.class, branch);
        long vehicle = jdbc.queryForObject("""
                INSERT INTO vehicles(vehicle_code, vehicle_type, brand, model, manufacturing_year, color,
                                     chassis_number, engine_number, reference_price, branch_id, status)
                VALUES(gen_random_uuid(), 'MOTO', 'MARCA', 'MODELO', 2025, 'ROJO', 'B2CHASIS', 'B2MOTOR', 7500, ?, 'RESERVED')
                RETURNING id
                """, Long.class, branch);
        applicationId = jdbc.queryForObject("""
                INSERT INTO credit_applications(application_code, application_number, currency, vehicle_price, down_payment,
                            financed_amount, compensatory_interest_rate, installment_count, customer_id, vehicle_id,
                            branch_id, status, resolved_at, resolved_by)
                VALUES(?, 'SOL-BRICK2', 'PEN', 7500, 1000, 6500, 1.7, 10, ?, ?, ?, 'APPROVED', ?, ?) RETURNING id
                """, Long.class, applicationCode, customer, vehicle, branch, OffsetDateTime.parse("2025-01-15T15:00:00Z"), actor);
        for (String type : new String[]{DEBT, ASSIGNMENT}) {
            jdbc.update("""
                    INSERT INTO contract_template_versions(template_type, version, file_name, docx, preview_pdf, uploaded_by)
                    VALUES(?, 1, 'plantilla.docx', decode('01', 'hex'), decode('02', 'hex'), ?)
                    """, type, actor);
            jdbc.update("UPDATE contract_template_series SET active_version = 1 WHERE template_type = ?", type);
        }
    }

    @Test
    void shouldIssueDatedContractsAndRetainOneSignedCopyWhenUploadIsRetried() throws Exception {
        /* Arrange */
        byte[] emitted = pdf(1);
        byte[] signed = pdf(2);
        var writer = authenticated(branch, true);
        var reader = authenticated(branch, false);
        when(renderer.render(any(), any(), anyString())).thenReturn(new ContractTemplatePdf.Result(emitted, 1));

        /* Act */
        var issue = issue(request(null), writer);
        var generated = body(issue);
        var code = generated.path("code").asText();
        var archive = archive(code, DEBT, SIGNING, signed, writer);
        var retry = archive(code, DEBT, SIGNING, signed, writer);
        var downloaded = mvc.perform(get(document(code, DEBT) + "/pdf").param("signed", "true").with(reader))
                .andReturn().getResponse();
        var state = mvc.perform(get(base()).with(reader)).andReturn().getResponse();

        /* Assert */
        assertThat(issue.getStatus()).isEqualTo(201);
        assertThat(generated.path("documents").size()).isEqualTo(2);
        assertThat(generated.path("schedule").size()).isEqualTo(10);
        assertThat(generated.at("/schedule/0/dueDate").asText()).isEqualTo("2025-02-15");
        assertThat(generated.at("/schedule/0/amount").decimalValue()).isEqualByComparingTo("761.00");
        assertThat(generated.at("/schedule/9/outstandingPrincipal").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(archive.getStatus()).isEqualTo(200);
        assertThat(body(retry)).isEqualTo(body(archive));
        assertThat(body(archive).at("/documents/0/archivedBy").asLong()).isEqualTo(actor);
        assertThat(body(archive).at("/documents/1/signedOn").isNull()).isTrue();
        assertThat(downloaded.getContentAsByteArray()).isEqualTo(signed);
        assertThat(downloaded.getHeader("Content-Disposition")).startsWith("attachment;");
        assertThat(body(state).at("/issues/0/code").asText()).isEqualTo(code);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM credits WHERE credit_application_id = ?", Integer.class,
                applicationId)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT snapshot #>> '{assignment,fields,ACTA_KILOMETRAJE}'
                FROM credit_contract_issues WHERE application_id = ?
                """, String.class, applicationId)).isEqualTo("________");
    }

    @Test
    void shouldRetainPastRevisionAndRejectWritesWhenRevisionIsStale() throws Exception {
        /* Arrange */
        var writer = authenticated(branch, true);
        byte[] pdf = pdf(1);
        when(renderer.render(any(), any(), anyString())).thenReturn(new ContractTemplatePdf.Result(pdf, 1));
        var first = body(issue(request(null), writer)).path("code").asText();

        /* Act */
        var second = issue(request(UUID.fromString(first)), writer);
        var staleUpload = archive(first, DEBT, SIGNING, pdf, writer);
        var staleIssue = issue(request(null), writer);
        var oldFile = mvc.perform(get(document(first, DEBT) + "/pdf").with(writer)).andReturn().getResponse();

        /* Assert */
        assertThat(second.getStatus()).isEqualTo(201);
        assertThat(body(second).path("revision").asInt()).isEqualTo(2);
        assertThat(staleUpload.getStatus()).isEqualTo(409);
        assertThat(staleIssue.getStatus()).isEqualTo(409);
        assertThat(oldFile.getContentAsByteArray()).isEqualTo(pdf);
    }

    @Test
    void shouldRejectAccessWhenBranchOrWritePermissionDoesNotMatch() throws Exception {
        /* Arrange */
        long otherBranch = jdbc.queryForObject("SELECT id FROM branches WHERE code = 'TINGO'", Long.class);
        var outside = authenticated(otherBranch, true);
        var reader = authenticated(branch, false);
        var creditOnly = principal(branch, "credit-applications:read");

        /* Act */
        var blockedCatalog = mvc.perform(get(base()).with(creditOnly)).andReturn().getResponse();
        var blockedRead = mvc.perform(get(base()).with(outside)).andReturn().getResponse();
        var blockedWrite = issue(request(null), reader);

        /* Assert */
        assertThat(blockedCatalog.getStatus()).isEqualTo(403);
        assertThat(blockedRead.getStatus()).isEqualTo(404);
        assertThat(blockedWrite.getStatus()).isEqualTo(403);
        verifyNoInteractions(renderer);
    }

    @Test
    void shouldKeepTheApplicationWithoutAnIssueWhenSecondRenderFails() throws Exception {
        /* Arrange */
        var writer = authenticated(branch, true);
        when(renderer.render(any(), any(), anyString())).thenReturn(new ContractTemplatePdf.Result(pdf(1), 1))
                .thenThrow(new ConflictException(ErrorCode.CREDIT_CONTRACT_UNAVAILABLE, "Converter unavailable"));

        /* Act */
        var response = issue(request(null), writer);

        /* Assert */
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM credit_contract_issues WHERE application_id = ?",
                Integer.class, applicationId)).isZero();
    }

    @Test
    void shouldRejectIncompleteCopyWhenItHasFewerPagesThanTheIssuedPdf() throws Exception {
        /* Arrange */
        var writer = authenticated(branch, true);
        when(renderer.render(any(), any(), anyString())).thenReturn(new ContractTemplatePdf.Result(pdf(2), 2));
        var issued = body(issue(request(null), writer)).path("code").asText();
        byte[] incomplete = pdf(1);

        /* Act */
        var response = archive(issued, ASSIGNMENT, SIGNING, incomplete, writer);

        /* Assert */
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(body(response).path("errorCode").asText()).isEqualTo("CREDIT_CONTRACT_PDF_INVALID");
    }

    private PrepareContractsRequest request(UUID expected) {
        return new PrepareContractsRequest(SIGNING, SIGNING, FIRST_DUE, expected, Map.of(
                "CLIENTE_DISTRITO", "TOCACHE", "CLIENTE_PROVINCIA", "TOCACHE",
                "CLIENTE_DEPARTAMENTO", "SAN MARTÍN", "VEHICULO_CLASE", "MOTOCICLETA",
                "VALOR_ADQUISICION", "7000", "GUARDA_DIRECCION", "JR. GUARDA 98",
                "GUARDA_DISTRITO", "TOCACHE", "GUARDA_PROVINCIA", "TOCACHE",
                "GUARDA_DEPARTAMENTO", "SAN MARTÍN", "PENALIDAD_RESTITUCION", "15"));
    }

    private MockHttpServletResponse issue(PrepareContractsRequest request, RequestPostProcessor session) throws Exception {
        return mvc.perform(post(base() + "/issues").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsBytes(request)).with(session)).andReturn().getResponse();
    }

    private MockHttpServletResponse archive(String code, String type, LocalDate date, byte[] pdf,
                                            RequestPostProcessor session) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, document(code, type) + "/signed")
                        .file(new MockMultipartFile("file", "firmado.pdf", "application/pdf", pdf))
                        .param("signedOn", date.toString()).param("confirmed", "true").with(session))
                .andReturn().getResponse();
    }

    private JsonNode body(MockHttpServletResponse response) throws IOException {
        return json.readTree(response.getContentAsByteArray());
    }

    private String base() {
        return "/api/credit-applications/" + applicationCode + "/contracts";
    }

    private String document(String code, String type) {
        return base() + "/issues/" + code + "/" + type;
    }

    private RequestPostProcessor authenticated(long branchId, boolean canWrite) {
        return canWrite ? principal(branchId, "credit-applications:read", "customers:read", "vehicles:read",
                "credit-applications:resolve") : principal(branchId, "credit-applications:read", "customers:read", "vehicles:read");
    }

    private RequestPostProcessor principal(long branchId, String... permissions) {
        return user(new SecurityPrincipal(actor, 0L, "OPERADORA", "admin@example.invalid", "hash", 1L, "ADMIN",
                branchId, "CENTRAL", true, AuthorityUtils.createAuthorityList(permissions)));
    }

    private static byte[] pdf(int pages) throws IOException {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream()) {
            for (int index = 0; index < pages; index++) {
                document.addPage(new PDPage());
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
