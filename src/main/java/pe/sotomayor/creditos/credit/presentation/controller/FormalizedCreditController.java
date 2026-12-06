package pe.sotomayor.creditos.credit.presentation.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizeCreditRequest;
import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizedCreditResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.FormalizeCreditUseCase;

import java.util.UUID;

/**
 * Expone la formalizacion y consulta del credito de una solicitud.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/credit-applications/{applicationCode}/formalized-credit")
@RequiredArgsConstructor
public class FormalizedCreditController {
    private final FormalizeCreditUseCase useCase;

    /**
     * Registra la formalizacion declarada.
     *
     * @param applicationCode solicitud aprobada
     * @param request         declaración de firma y primera fecha
     * @return crédito creado
     */
    @PostMapping
    public ResponseEntity<FormalizedCreditResponse> formalize(
            @PathVariable UUID applicationCode,
            @Valid @RequestBody FormalizeCreditRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(useCase.formalize(applicationCode, request));
    }

    /**
     * Consulta el credito de una solicitud.
     *
     * @param applicationCode solicitud de origen
     * @return credito y cuotas persistidas
     */
    @GetMapping
    public ResponseEntity<FormalizedCreditResponse> get(@PathVariable UUID applicationCode) {
        return ResponseEntity.ok(useCase.get(applicationCode));
    }
}
