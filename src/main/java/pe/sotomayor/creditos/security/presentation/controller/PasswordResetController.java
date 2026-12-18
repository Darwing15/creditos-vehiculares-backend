package pe.sotomayor.creditos.security.presentation.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.security.application.dto.auth.request.ForgotPasswordRequest;
import pe.sotomayor.creditos.security.application.dto.auth.request.ResetPasswordRequest;
import pe.sotomayor.creditos.security.application.service.auth.PasswordResetService;
import pe.sotomayor.creditos.security.infrastructure.security.service.PasswordResetMail;

/**
 * Expone la solicitud y confirmacion de recuperacion de contraseña sin sesion.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@SecurityRequirements
public class PasswordResetController {

    private final PasswordResetMail mail;
    private final PasswordResetService passwords;

    /**
     * Solicita el envio de un enlace al correo registrado.
     *
     * @param request correo de acceso que se quiere recuperar
     * @return 202 si se acepto la solicitud sin revelar el estado de la cuenta,
     * o 503 si el servicio no esta disponible
     */
    @Operation(summary = "Solicitar enlace para restablecer la contraseña")
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(
            @Valid
            @RequestBody
            ForgotPasswordRequest request) {
        if (mail.request(request.email())) {
            return ResponseEntity.accepted().build();
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }

    /**
     * Restablece la contraseña con un enlace vigente y revoca las sesiones anteriores.
     *
     * @param request codigo de recuperacion y nueva contraseña
     */
    @Operation(summary = "Restablecer la contraseña con un enlace de un solo uso")
    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        mail.notifyPasswordChanged(passwords.reset(request));
    }
}
