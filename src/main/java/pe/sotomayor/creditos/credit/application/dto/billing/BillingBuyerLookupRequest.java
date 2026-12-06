package pe.sotomayor.creditos.credit.application.dto.billing;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * RUC que el operador desea consultar para el borrador de factura.
 *
 * @param ruc numero del comprador de once digitos ASCII
 * @author DarwinG
 */
public record BillingBuyerLookupRequest(
        @NotNull @Pattern(regexp = "[0-9]{11}") String ruc) {
}
