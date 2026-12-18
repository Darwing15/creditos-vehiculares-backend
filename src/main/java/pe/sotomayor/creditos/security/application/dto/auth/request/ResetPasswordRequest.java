package pe.sotomayor.creditos.security.application.dto.auth.request;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import pe.sotomayor.creditos.security.domain.model.PasswordPolicy;

/**
 * Contiene el enlace de recuperacion y la contraseña que lo consumira.
 *
 * @param token       codigo enviado por correo
 * @param newPassword nueva contraseña sin normalizar
 * @author DarwinG
 */
public record ResetPasswordRequest(
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{43}")
        String token,

        @NotBlank
        @Size(
                min = PasswordPolicy.MIN_LENGTH,
                max = PasswordPolicy.BCRYPT_MAX_BYTES
        )
        String newPassword
) {

    /**
     * Valida la longitud en bytes segun el limite de BCrypt.
     *
     * @return si la nueva contraseña cabe en el limite de bytes
     */
    @JsonIgnore
    @AssertTrue(message = "La contraseña no puede superar 72 bytes en UTF-8.")
    public boolean isNewPasswordWithinBcryptLimit() {
        return PasswordPolicy.fitsBcrypt(newPassword);
    }

    /**
     * Devuelve una representacion apta para diagnosticos.
     *
     * @return nombre del tipo sin sus valores confidenciales
     */
    @Override
    public String toString() {
        return "ResetPasswordRequest";
    }
}
