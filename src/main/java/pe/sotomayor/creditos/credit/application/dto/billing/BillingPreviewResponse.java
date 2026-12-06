package pe.sotomayor.creditos.credit.application.dto.billing;

import java.math.BigDecimal;

import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft;
import pe.sotomayor.creditos.customers.domain.model.enumeration.CustomerDocumentType;

/**
 * Reune las condiciones del credito y los datos disponibles para el borrador de comprobante.
 *
 * @param creditNumber                numero comercial del credito
 * @param currency                    moneda contractual de los importes
 * @param vehiclePrice                precio del vehiculo pactado al formalizar
 * @param agreedDownPayment           inicial pactada, independiente de su cobro efectivo
 * @param financedAmount              capital financiado
 * @param remainingInstallmentBalance suma de saldos de cuota, o {@code null} si el cronograma esta incompleto
 * @param settled                     indica que el credito esta liquidado y el cronograma completo tiene saldo cero
 * @param buyer                       cliente del credito, o {@code null} si su ficha ya no es visible
 * @param vehicle                     unidad del credito, o {@code null} si su ficha ya no es visible
 * @param company                     identidad fiscal configurada, pendiente de confirmar como emisor de la operacion
 * @param draft                       version guardada, o {@code null} en un credito sin borrador
 * @author DarwinG
 */
public record BillingPreviewResponse(
        String creditNumber,
        FinancingCurrency currency,
        BigDecimal vehiclePrice,
        BigDecimal agreedDownPayment,
        BigDecimal financedAmount,
        BigDecimal remainingInstallmentBalance,
        boolean settled,
        Buyer buyer,
        VehicleItem vehicle,
        ConfiguredCompany company,
        BillingDraft draft) {

    /**
     * Identificacion del cliente guardada en su ficha.
     *
     * @param name           nombre completo
     * @param documentType   tipo de documento de identidad
     * @param documentNumber numero del documento, incluidos los ceros iniciales
     */
    public record Buyer(
            String name,
            CustomerDocumentType documentType,
            String documentNumber) {
    }

    /**
     * Datos de inventario que identifican la unidad financiada.
     *
     * @param description   tipo, marca y modelo del vehiculo
     * @param chassisNumber numero de chasis
     */
    public record VehicleItem(
            String description,
            String chassisNumber) {
    }

    /**
     * Identidad fiscal de la empresa registrada en la configuracion global.
     *
     * @param legalName     razon social
     * @param taxId         RUC de la empresa configurada
     * @param fiscalAddress domicilio fiscal
     */
    public record ConfiguredCompany(
            String legalName,
            String taxId,
            String fiscalAddress) {
    }
}
