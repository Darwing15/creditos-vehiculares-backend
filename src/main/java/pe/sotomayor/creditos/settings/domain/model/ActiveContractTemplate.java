package pe.sotomayor.creditos.settings.domain.model;

/**
 * Copia del Word activo y su versión al consultar el catálogo.
 *
 * @author DarwinG
 */
public record ActiveContractTemplate(ContractTemplateType type, int version, byte[] docx) {
}
