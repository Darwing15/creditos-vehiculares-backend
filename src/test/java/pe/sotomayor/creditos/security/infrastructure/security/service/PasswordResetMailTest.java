package pe.sotomayor.creditos.security.infrastructure.security.service;

import jakarta.mail.AuthenticationFailedException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

import pe.sotomayor.creditos.security.application.service.auth.PasswordResetService;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class PasswordResetMailTest {

    @Mock
    private PasswordResetService passwords;

    @Mock
    private MailSender sender;

    private PasswordResetMail mail;

    @AfterEach
    void tearDown() {
        mail.shutdown();
    }

    @ParameterizedTest
    @CsvSource({
            "535-5.7.8, 535-5.7.8",
            "534 5.7.9, 534 5.7.9",
            "535, 535",
            "Authentication failed, sin código SMTP"
    })
    void shouldLogOnlySafeDiagnosticsWhenSmtpAuthenticationFails(
            String response, String expectedCode, CapturedOutput output) {
        /* Arrange */
        mail = new PasswordResetMail(passwords, Optional.of(sender),
                "https://creditos.example.test", "avisos@example.test");
        String email = "operador@example.test";
        String token = "token-de-prueba";
        var delivery = new PasswordResetService.Delivery(email, token);
        when(passwords.issue(email)).thenReturn(Optional.of(delivery));
        var rejection = new AuthenticationFailedException(
                response + " " + email + " clave-privada\r\n" + token);
        doThrow(new MailAuthenticationException(rejection)).when(sender).send(any(SimpleMailMessage.class));

        /* Act */
        boolean accepted = mail.request(email);

        /* Assert */
        assertThat(accepted).isTrue();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(output.getAll())
                        .contains("Falló la autenticación SMTP (MailAuthenticationException, " + expectedCode + ")")
                        .contains("spring.mail.username", "spring.mail.password")
                        .doesNotContain(email, token, "clave-privada", "avisos@example.test"));
        verify(sender).send(any(SimpleMailMessage.class));
    }
}
