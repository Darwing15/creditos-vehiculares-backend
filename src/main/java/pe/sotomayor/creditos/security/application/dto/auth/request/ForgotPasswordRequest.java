package pe.sotomayor.creditos.security.application.dto.auth.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Identifica la direccion a la que se solicita enviar un enlace de recuperacion.
 *
 * @param email correo electronico de acceso
 * @author DarwinG
 */
public record ForgotPasswordRequest(
        @NotBlank
        @Email
        @Size(max = 120)
        String email) {

    /**
     * Normaliza el correo antes de aplicar las restricciones de validacion.
     *
     * @param email correo recibido en la solicitud
     */
    public ForgotPasswordRequest {
        if (email != null) {
            email = email.strip().toLowerCase(Locale.ROOT);
        }
    }
}
