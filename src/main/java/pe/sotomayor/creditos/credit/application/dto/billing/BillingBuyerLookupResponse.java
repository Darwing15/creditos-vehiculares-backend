package pe.sotomayor.creditos.credit.application.dto.billing;

/**
 * Datos minimos para autocompletar el comprador de la factura en borrador.
 *
 * @param ruc numero consultado
 * @param legalName nombre o razon social asociados a ese RUC
 * @author DarwinG
 */
public record BillingBuyerLookupResponse(String ruc, String legalName) {
}
