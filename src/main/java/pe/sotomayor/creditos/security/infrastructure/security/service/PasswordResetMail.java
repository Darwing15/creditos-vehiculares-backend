package pe.sotomayor.creditos.security.infrastructure.security.service;

import jakarta.mail.AuthenticationFailedException;
import jakarta.annotation.PreDestroy;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

import pe.sotomayor.creditos.security.application.service.auth.PasswordResetService;

import java.net.URI;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Despacha correos de recuperacion con una cola acotada y un origen web configurado.
 *
 * @author DarwinG
 */
@Component
@Slf4j
public class PasswordResetMail {

    /** Código SMTP al inicio de una respuesta simple o multilínea, con estado ampliado opcional. */
    private static final Pattern SMTP_STATUS = Pattern.compile(
            "^[45]\\d{2}(?:[ -][45]\\.\\d{1,3}\\.\\d{1,3})?(?=\\s|-|$)");

    private final PasswordResetService passwords;
    private final Optional<MailSender> mail;
    private final URI frontendOrigin;
    private final String from;
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
            2, 2, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32),
            Thread.ofPlatform().name("password-reset-", 1).factory());

    /**
     * Configura el transporte y el origen confiable de los enlaces.
     *
     * @param passwords      servicio de emision de enlaces
     * @param mail           transporte de correo disponible en el entorno
     * @param frontendOrigin origen publico del frontend
     * @param from           direccion de correo remitente
     */
    public PasswordResetMail(
            PasswordResetService passwords, Optional<MailSender> mail,
            @Value("${app.security.password-reset.frontend-origin:}") String frontendOrigin,
            @Value("${app.security.password-reset.from:}") String from) {
        this.passwords = passwords;
        this.mail = mail;
        this.frontendOrigin = parseOrigin(frontendOrigin);
        this.from = from;
    }

    /**
     * Encola toda la solicitud para responder sin esperar la consulta de la cuenta o el SMTP.
     *
     * @param email correo de acceso normalizado
     * @return si la recuperacion esta configurada y hay capacidad para atenderla
     */
    public boolean request(String email) {
        return enqueue(() -> passwords.issue(email).ifPresent(delivery -> {
            URI link = frontendOrigin.resolve("/restablecer-contrasena#token=" + delivery.token());
            send(delivery.email(), "Restablece tu contraseña", """
                    Abre este enlace para elegir una nueva contraseña:
                    
                    %s
                    
                    El enlace vence en %d minutos. Si tú no solicitaste el cambio, ignora este correo.
                    """.formatted(link, PasswordResetService.LINK_LIFETIME.toMinutes()));
        }));
    }

    /**
     * Encola el aviso después de que se confirma el cambio de contraseña.
     *
     * @param email correo de la cuenta cuya contraseña se restablecio
     */
    public void notifyPasswordChanged(String email) {
        if (!enqueue(() -> send(email, "Se restableció tu contraseña", """
                Se restableció la contraseña de tu cuenta y se cerraron sus sesiones anteriores.
                Si tú no realizaste este cambio, contacta con el administrador del sistema.
                """))) {
            log.warn("No se pudo encolar el aviso de contraseña restablecida.");
        }
    }

    /**
     * Acepta tareas solo cuando el transporte esta disponible y tiene capacidad.
     *
     * @param task trabajo que consulta la cuenta o entrega el correo
     * @return si el trabajo se acepto
     */
    private boolean enqueue(Runnable task) {
        if (mail.isEmpty() || frontendOrigin == null || from.isBlank()) {
            return false;
        }
        try {
            executor.execute(() -> {
                try {
                    task.run();
                } catch (MailAuthenticationException failure) {
                    log.warn("Falló la autenticación SMTP (MailAuthenticationException, {}). "
                                    + "Revisa spring.mail.username y spring.mail.password en la configuración activa.",
                            authenticationStatus(failure));
                } catch (RuntimeException failure) {
                    log.warn("Falló un trabajo de recuperación de contraseña ({})",
                            failure.getClass().getSimpleName());
                }
            });
            return true;
        } catch (RejectedExecutionException ignored) {
            return false;
        }
    }

    /**
     * Limita el diagnóstico a los códigos SMTP. El texto libre del servidor
     * puede contener datos de la cuenta o de la solicitud.
     *
     * @param failure error de autenticación del transporte de correo
     * @return código SMTP o una indicación de que el proveedor omitió el código
     */
    private static String authenticationStatus(MailAuthenticationException failure) {
        if (failure.getCause() instanceof AuthenticationFailedException rejection && rejection.getMessage() != null) {
            var status = SMTP_STATUS.matcher(rejection.getMessage());
            if (status.lookingAt()) {
                return status.group();
            }
        }
        return "sin código SMTP";
    }

    /**
     * Entrega un mensaje de texto sin incluir su contenido en los registros.
     *
     * @param to      destinatario
     * @param subject asunto
     * @param text    cuerpo del mensaje
     */
    private void send(String to, String subject, String text) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mail.orElseThrow().send(message);
    }

    /**
     * Valida el origen configurado. HTTP se admite para desarrollo en localhost.
     *
     * @param value origen publico o una cadena vacia si aun no se configuro
     * @return origen aceptado o nulo si falta la configuracion
     */
    private static URI parseOrigin(String value) {
        if (value.isBlank()) {
            return null;
        }
        URI origin = URI.create(value.strip());
        String host = origin.getHost();
        boolean localHttp = "http".equalsIgnoreCase(origin.getScheme())
                && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host));
        if (host == null || (!"https".equalsIgnoreCase(origin.getScheme()) && !localHttp)
                || origin.getUserInfo() != null
                || origin.getQuery() != null
                || origin.getFragment() != null
                || (!origin.getPath().isEmpty()
                && !"/".equals(origin.getPath()))) {
            throw new IllegalArgumentException("Configura un origen web con HTTPS para la recuperación.");
        }
        return origin;
    }

    /**
     * Cierra el despachador de correo cuando se detiene la aplicacion.
     */
    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
