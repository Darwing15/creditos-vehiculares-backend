package pe.sotomayor.creditos.security.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pe.sotomayor.creditos.security.application.dto.auth.request.ForgotPasswordRequest;
import pe.sotomayor.creditos.security.application.dto.auth.request.LoginRequest;
import pe.sotomayor.creditos.security.application.dto.auth.request.ResetPasswordRequest;
import pe.sotomayor.creditos.security.domain.model.entity.Branch;
import pe.sotomayor.creditos.security.domain.model.entity.Role;
import pe.sotomayor.creditos.security.domain.model.entity.User;
import pe.sotomayor.creditos.security.domain.repository.BranchRepository;
import pe.sotomayor.creditos.security.domain.repository.RoleRepository;
import pe.sotomayor.creditos.security.domain.repository.UserRepository;
import pe.sotomayor.creditos.security.support.SecurityIntegrationConfig;

import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@ActiveProfiles("security-integration")
@Tag("integration")
@SpringBootTest(classes = SecurityIntegrationConfig.class, properties = {
        "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.password-reset.frontend-origin=https://creditos.example.test",
        "app.security.password-reset.from=cuentas@example.test"})
@AutoConfigureMockMvc
class PasswordResetFlowTest {

    private static final String EMAIL = "recover@example.test";
    private static final String ORIGINAL = "initial password for reset";
    private static final String REPLACEMENT = "replacement password for reset";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UserRepository users;
    @Autowired
    private RoleRepository roles;
    @Autowired
    private BranchRepository branches;
    @Autowired
    private PasswordEncoder encoder;
    @MockitoBean
    private MailSender mail;

    @Test
    void shouldConsumeTheLinkAndRevokeExistingSessionsWhenThePasswordIsReset() throws Exception {
        /* Arrange */
        Branch branch = branches.saveAndFlush(Branch.builder().code("RESET").name("Reset")
                .address("Av. de pruebas 1").build());
        Role role = roles.saveAndFlush(Role.builder().name("PASSWORD RESET").description("Test").build());
        User account = users.saveAndFlush(User.builder().email(EMAIL).password(encoder.encode(ORIGINAL))
                .fullName("Operador de prueba").branch(branch).role(role).build());
        var messages = new LinkedBlockingQueue<SimpleMailMessage>();
        doAnswer(invocation -> {
            messages.add(invocation.getArgument(0));
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
        String previousJwt = json.readTree(login(ORIGINAL).getResponse().getContentAsString()).path("token").asText();

        /* Act */
        var unknown = submit("/forgot-password", new ForgotPasswordRequest("unknown@example.test"));
        var request = submit("/forgot-password", Map.of("email", " " + EMAIL.toUpperCase(Locale.ROOT) + " "));
        SimpleMailMessage recovery = messages.poll(10, TimeUnit.SECONDS);
        if (recovery == null) throw new IllegalStateException("No llegó el correo de recuperación.");
        URI link = URI.create(recovery.getText().lines().filter(line -> line.startsWith("https://"))
                .findFirst().orElseThrow());
        String token = link.getFragment().substring("token=".length());
        User issued = users.findById(account.getId()).orElseThrow();
        var rejectedPassword = submit("/reset-password", new ResetPasswordRequest(token, "🔒".repeat(19)));
        var confirmation = new ResetPasswordRequest(token, REPLACEMENT);
        var reset = submit("/reset-password", confirmation);
        var replay = submit("/reset-password", confirmation);
        var previousSession = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + previousJwt))
                .andReturn().getResponse();
        var oldLogin = login(ORIGINAL);
        var newLogin = login(REPLACEMENT);
        var notice = messages.poll(10, TimeUnit.SECONDS);

        /* Assert */
        assertThat(request.getResponse().getStatus()).isEqualTo(202);
        assertThat(unknown.getResponse().getStatus()).isEqualTo(202);
        assertThat(request.getResponse().getContentAsString()).isEmpty();
        assertThat(unknown.getResponse().getContentAsString()).isEmpty();
        assertThat(recovery.getTo()).containsExactly(EMAIL);
        assertThat(link.getHost()).isEqualTo("creditos.example.test");
        assertThat(link.getPath()).isEqualTo("/restablecer-contrasena");
        assertThat(issued.getPasswordResetTokenHash()).matches("[a-f0-9]{64}").isNotEqualTo(token);
        assertThat(rejectedPassword.getResponse().getStatus()).isEqualTo(400);
        assertThat(reset.getResponse().getStatus()).isEqualTo(204);
        assertThat(replay.getResponse().getStatus()).isEqualTo(400);
        assertThat(json.readTree(replay.getResponse().getContentAsString()).path("errorCode").asText())
                .isEqualTo("PASSWORD_RESET_TOKEN_INVALID");
        assertThat(previousJwt).isNotBlank();
        assertThat(previousSession.getStatus()).isEqualTo(401);
        assertThat(oldLogin.getResponse().getStatus()).isEqualTo(401);
        assertThat(newLogin.getResponse().getStatus()).isEqualTo(200);
        assertThat(notice).isNotNull();
        assertThat(notice.getTo()).containsExactly(EMAIL);
        assertThat(notice.getSubject()).isEqualTo("Se restableció tu contraseña");
    }

    private MvcResult login(String password) throws Exception {
        return submit("/login", new LoginRequest(EMAIL, password));
    }

    private MvcResult submit(String path, Object body) throws Exception {
        return mvc.perform(post("/api/auth" + path).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andReturn();
    }
}
