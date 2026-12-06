package pe.sotomayor.creditos.settings.domain.model;

/**
 * Identidad fiscal global con la version de la fila persistida.
 *
 * @author DarwinG
 */
public record CompanySettings(
        String legalName,
        String taxId,
        String fiscalAddress,
        long version) {
}
