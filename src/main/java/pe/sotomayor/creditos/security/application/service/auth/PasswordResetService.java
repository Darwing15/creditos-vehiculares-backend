package pe.sotomayor.creditos.security.application.service.auth;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.security.application.dto.auth.request.ResetPasswordRequest;
import pe.sotomayor.creditos.security.domain.model.entity.User;
import pe.sotomayor.creditos.security.domain.repository.UserRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.PasswordReuseException;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

/**
 * Emite enlaces de recuperacion y restablece la contraseña en una transaccion.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PasswordResetService {

    /**
     * Tiempo de validez desde la emision del enlace.
     */
    public static final Duration LINK_LIFETIME = Duration.ofMinutes(15);

    private static final Duration RESEND_WAIT = Duration.ofMinutes(2);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Clock clock;

    /**
     * Emite un enlace para una cuenta disponible y limita los reenvios por cuenta.
     *
     * @param email correo de acceso previamente normalizado
     * @return datos para enviar el correo tras confirmar la transaccion, o vacio
     */
    public Optional<Delivery> issue(String email) {
        Instant now = clock.instant();
        return users.findForAuthenticationByEmail(email)
                .filter(User::isAvailableForAuthentication)
                .filter(user -> user.getPasswordResetExpiresAt() == null
                        || !user.getPasswordResetExpiresAt().minus(LINK_LIFETIME)
                        .plus(RESEND_WAIT).isAfter(now))
                .map(user -> {
                    byte[] random = new byte[32];
                    RANDOM.nextBytes(random);
                    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
                    user.setPasswordResetTokenHash(tokenHash(token));
                    user.setPasswordResetExpiresAt(now.plus(LINK_LIFETIME));
                    user.setPasswordResetTokenVersion(user.getTokenVersion());
                    users.saveAndFlush(user);
                    return new Delivery(user.getEmail(), token);
                });
    }

    /**
     * Consume un enlace vigente y cambia la contraseña y la version de sesiones juntas.
     * La version de fila de JPA impide que dos solicitudes consuman el mismo enlace.
     *
     * @param request codigo del enlace y contraseña validados con Bean Validation
     * @return correo registrado para avisar del cambio
     * @throws ValidationException    si el enlace dejo de ser valido
     * @throws PasswordReuseException si la contraseña coincide con la actual
     */
    public String reset(ResetPasswordRequest request) {
        Instant now = clock.instant();
        User user = users.findByPasswordResetTokenHash(tokenHash(request.token()))
                .filter(User::isAvailableForAuthentication)
                .filter(account -> account.getPasswordResetExpiresAt().isAfter(now)
                        && Objects.equals(account.getPasswordResetTokenVersion(), account.getTokenVersion()))
                .orElseThrow(() -> new ValidationException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID,
                        "El enlace es inválido, venció o ya se utilizó."));

        if (encoder.matches(request.newPassword(), user.getPassword())) {
            throw new PasswordReuseException();
        }
        user.setPassword(encoder.encode(request.newPassword()));
        user.increaseTokenVersion();
        users.saveAndFlush(user);
        return user.getEmail();
    }

    /**
     * Calcula la huella persistida del codigo con entropia de 256 bits.
     *
     * @param token codigo del enlace
     * @return huella SHA-256 en hexadecimal
     */
    private static String tokenHash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no está disponible.", exception);
        }
    }

    /**
     * Datos que se conservan en memoria hasta entregar el enlace al transporte de correo.
     *
     * @param email correo registrado
     * @param token codigo de un solo uso
     */
    public record Delivery(String email, String token) {

        /**
         * Devuelve una representacion apta para diagnosticos.
         *
         * @return nombre del tipo sin sus valores confidenciales
         */
        @Override
        public String toString() {
            return "Delivery";
        }
    }
}
