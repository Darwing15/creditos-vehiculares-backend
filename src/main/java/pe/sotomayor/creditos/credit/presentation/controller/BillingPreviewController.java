package pe.sotomayor.creditos.credit.presentation.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.credit.application.dto.billing.BillingBuyerLookupRequest;
import pe.sotomayor.creditos.credit.application.dto.billing.BillingBuyerLookupResponse;
import pe.sotomayor.creditos.credit.application.dto.billing.BillingPreviewResponse;
import pe.sotomayor.creditos.credit.application.dto.billing.SaveBillingDraftRequest;
import pe.sotomayor.creditos.credit.application.service.billing.BillingBuyerLookupService;
import pe.sotomayor.creditos.credit.application.service.billing.BillingDraftService;
import pe.sotomayor.creditos.credit.application.service.billing.BillingPreviewService;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft;

/**
 * Expone la consulta y el guardado del borrador para un credito formalizado.
 *
 * @author DarwinG
 */
@RestController
@RequiredArgsConstructor
public class BillingPreviewController {
    private final BillingPreviewService previews;
    private final BillingBuyerLookupService buyers;
    private final BillingDraftService drafts;

    /**
     * Consulta los datos del credito de la sucursal autenticada.
     * Requiere permisos de lectura de creditos, clientes y vehiculos.
     *
     * @param creditCode identificador publico del credito
     * @return datos del borrador con una directiva que impide conservar la respuesta en cache
     */
    @GetMapping("/api/credits/{creditCode}/billing-preview")
    public ResponseEntity<BillingPreviewResponse> get(@PathVariable UUID creditCode) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(previews.get(creditCode));
    }

    /**
     * Consulta la razon social del RUC ingresado para una factura en borrador.
     * Aplica los permisos de lectura y el alcance de sucursal del borrador.
     *
     * @param creditCode identificador publico del credito
     * @param request RUC del comprador
     * @return RUC y razon social con una directiva que impide guardar la respuesta en cache
     */
    @PostMapping("/api/credits/{creditCode}/billing-preview/buyer-lookups")
    public ResponseEntity<BillingBuyerLookupResponse> lookupBuyer(
            @PathVariable UUID creditCode, @Valid @RequestBody BillingBuyerLookupRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(buyers.lookup(creditCode, request.ruc()));
    }

    /**
     * Guarda una revision del borrador de la sucursal autenticada.
     * Requiere lectura de creditos, clientes e inventario y permiso de resolver solicitudes.
     *
     * @param creditCode identificador publico del credito
     * @param request tipo, comprador de factura y version de partida
     * @return revision guardada con una directiva que evita conservarla en cache HTTP
     */
    @PutMapping("/api/credits/{creditCode}/billing-draft")
    public ResponseEntity<BillingDraft> saveDraft(
            @PathVariable UUID creditCode, @Valid @RequestBody SaveBillingDraftRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(drafts.save(creditCode, request));
    }
}
