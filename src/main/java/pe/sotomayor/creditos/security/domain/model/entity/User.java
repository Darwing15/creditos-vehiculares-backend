package pe.sotomayor.creditos.security.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import pe.sotomayor.creditos.shared.persistence.ActivatableEntity;

import java.time.Instant;

/**
 * Representa un usuario del sistema.
 *
 * <p>
 * Un usuario es una persona autorizada para acceder a la aplicacion.
 * Cada usuario pertenece a un rol de seguridad y a una sucursal.
 * </p>
 *
 * <p>
 * La autenticacion se realiza mediante correo electronico y contraseña.
 * </p>
 *
 * @author DarwinG
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class User extends ActivatableEntity {

    /**
     * Nombre completo del usuario.
     */
    @NotBlank
    @Size(max = 150)
    @Column(
            name = "full_name",
            nullable = false,
            length = 150
    )
    private String fullName;

    /**
     * Correo electronico del usuario.
     * <p>
     * Debe ser unico dentro del sistema y sera utilizado
     * como identificador para el inicio de sesion.
     */
    @NotBlank
    @Email
    @Size(max = 120)
    @Column(
            name = "email",
            nullable = false,
            unique = true,
            length = 120
    )
    private String email;

    /**
     * Contraseña cifrada del usuario.
     * <p>
     * El valor almacenado corresponde al resultado del
     * algoritmo de cifrado utilizado por la aplicacion.
     */
    @NotBlank
    @Size(max = 255)
    @Column(
            name = "password",
            nullable = false,
            length = 255
    )
    private String password;

    /**
     * Version de revocacion de sesiones. Los JWT anteriores dejan de ser validos
     * al incrementar este valor; el valor inicial tambien se aplica al builder.
     */
    @Builder.Default
    @Column(
            name = "token_version",
            nullable = false
    )
    private Long tokenVersion = 1L;

    /**
     * Huella SHA-256 del enlace de recuperacion vigente.
     */
    @Column(
            name = "password_reset_token_hash",
            length = 64
    )
    private String passwordResetTokenHash;

    /**
     * Instante a partir del cual se rechaza el enlace.
     */
    @Column(name = "password_reset_expires_at")
    private Instant passwordResetExpiresAt;

    /**
     * Version de seguridad de la cuenta al emitir el enlace.
     */
    @Column(name = "password_reset_token_version")
    private Long passwordResetTokenVersion;

    /**
     * Rol asignado al usuario.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "role_id",
            nullable = false
    )
    private Role role;

    /**
     * Sucursal a la que pertenece el usuario.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "branch_id",
            nullable = false
    )
    private Branch branch;

    /**
     * Version de concurrencia administrada por Hibernate; una escritura basada en
     * una version anterior se rechaza para evitar la perdida de cambios.
     */
    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;

    /**
     * Comprueba los estados que permiten iniciar sesion o recuperar la cuenta.
     *
     * @return si el usuario y sus relaciones permiten autenticacion
     */
    public boolean isAvailableForAuthentication() {
        return Boolean.TRUE.equals(getActive())
                && Boolean.FALSE.equals(getDeleted())
                && role != null && Boolean.FALSE.equals(role.getDeleted())
                && branch != null && Boolean.TRUE.equals(branch.getActive())
                && Boolean.FALSE.equals(branch.getDeleted())
                && tokenVersion != null && tokenVersion > 0;
    }

    /**
     * Incrementa la version que deben presentar los tokens del usuario.
     *
     * <p>El servicio debe persistir el cambio en su transaccion para que la
     * revocacion sea visible. Se utiliza cuando cambia la contraseña, se cierran
     * sesiones o se modifica informacion de seguridad que exige una nueva sesion.
     * No sustituye la version de concurrencia JPA.</p>
     */
    public void increaseTokenVersion() {

        this.tokenVersion++;
        this.passwordResetTokenHash = null;
        this.passwordResetExpiresAt = null;
        this.passwordResetTokenVersion = null;
    }

}
