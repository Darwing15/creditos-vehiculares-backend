package pe.sotomayor.creditos.credit.presentation.controller;

import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.credit.application.dto.creditapplication.response.CreditApplicationResolverResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationResolverUseCase;

/**
 * Expone el nombre del responsable asociado a una solicitud visible.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/credit-applications")
@RequiredArgsConstructor
public class CreditApplicationResolverController {
    private final GetCreditApplicationResolverUseCase useCase;

    /**
     * Consulta el responsable registrado de la solicitud.
     *
     * @param applicationCode código público de la solicitud
     * @return identificador y nombre actual disponible
     */
    @GetMapping("/{applicationCode}/resolver")
    public ResponseEntity<CreditApplicationResolverResponse> getResolver(@PathVariable UUID applicationCode) {
        return ResponseEntity.ok(useCase.getResolver(applicationCode));
    }
}
