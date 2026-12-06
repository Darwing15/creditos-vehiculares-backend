package pe.sotomayor.creditos.credit.domain.model.valueobject;

/**
 * Version fiscal guardada para continuar la preparacion del comprobante.
 *
 * @param type tipo de comprobante seleccionado
 * @param buyerDocumentType tipo de documento del comprador
 * @param buyerDocumentNumber documento asociado a esta revision
 * @param buyerName nombre o razon social asociados a esta revision
 * @param version version correlativa del borrador en el credito
 * @author DarwinG
 */
public record BillingDraft(
        Type type,
        BuyerDocumentType buyerDocumentType,
        String buyerDocumentNumber,
        String buyerName,
        int version) {

    /**
     * Tipos de comprobante que se pueden preparar como borrador.
     *
     * @author DarwinG
     */
    public enum Type {
        BOLETA, FACTURA
    }

    /**
     * Documentos de comprador admitidos en el borrador fiscal.
     *
     * @author DarwinG
     */
    public enum BuyerDocumentType {
        DNI, CE, RUC
    }
}
