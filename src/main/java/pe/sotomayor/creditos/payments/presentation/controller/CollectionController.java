package pe.sotomayor.creditos.payments.presentation.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.request.RegisterPaymentRequest;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionPage;
import pe.sotomayor.creditos.payments.application.dto.response.UpcomingPage;
import pe.sotomayor.creditos.payments.application.dto.response.PaymentResponse;

import pe.sotomayor.creditos.payments.application.usecase.ListCollectionsUseCase;
import pe.sotomayor.creditos.payments.application.usecase.RegisterPaymentUseCase;

import java.util.UUID;

/**
 * Expone la cartera, los avisos y el registro de pagos de la sucursal autenticada.
 *
 * @author DarwinG
 */
@RestController
@Validated
@RequestMapping("/api/collections")
@RequiredArgsConstructor
public class CollectionController {

    private final ListCollectionsUseCase collections;
    private final RegisterPaymentUseCase payments;

    /**
     * Consulta la cartera y los indicadores de la fecha comercial.
     *
     * @param search busqueda por nombre de cliente o numero de credito
     * @param band   tramo de atraso
     * @param page   indice de pagina desde cero
     * @param size   maximo de filas por pagina
     * @return cartera filtrada e indicadores de la sucursal
     */
    @GetMapping
    public CollectionPage list(
            @RequestParam(defaultValue = "") @Size(max = 150) String search,
            @RequestParam(defaultValue = "ALL") CollectionBand band,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return collections.list(search, band, page, size);
    }

    /**
     * Aplica un pago contractual y devuelve la misma confirmacion en un reintento.
     *
     * @param creditCode codigo publico del credito
     * @param number     numero de cuota
     * @param request    monto, medio y clave de reintento
     * @return confirmacion del pago
     */
    @PostMapping("/{creditCode}/installments/{number}/payments")
    public PaymentResponse register(@PathVariable UUID creditCode,
                                    @PathVariable @Min(1) @Max(12) int number,
                                    @Valid @RequestBody RegisterPaymentRequest request) {
        return payments.register(creditCode, number, request);
    }

    /**
     * Obtiene los avisos de la campana sin cambiar la cartera exigible.
     *
     * @param page pagina desde cero
     * @param size maximo de avisos o cero para el contador
     * @return vencimientos de la sede de la sesion
     */
    @GetMapping("/upcoming")
    public UpcomingPage upcoming(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(0) @Max(50) int size) {
        return collections.upcoming(page, size);
    }
}
