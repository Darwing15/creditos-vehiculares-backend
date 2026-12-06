package pe.sotomayor.creditos.credit.application.dto.billing;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.Type;

/**
 * Datos revisados por el operador para guardar una nueva revision.
 *
 * @param type tipo de comprobante
 * @param buyerRuc RUC del comprador de una factura, nulo en boleta
 * @param buyerName razon social del comprador de una factura, nula en boleta
 * @param expectedVersion version consultada o {@code null} para el primer guardado
 * @author DarwinG
 */
public record SaveBillingDraftRequest(
        @NotNull Type type,
        @Pattern(regexp = "[0-9]{11}") String buyerRuc,
        @Size(max = 180) String buyerName,
        @Positive Integer expectedVersion) {
}
