package pe.sotomayor.creditos.settings.application.port;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;

/**
 * Convierte una plantilla versionada con los datos y la referencia de una emisión.
 *
 * @author DarwinG
 */
public interface ContractTemplatePdf {

    /** Genera el PDF y devuelve el número de páginas inspeccionadas. */
    Result render(byte[] docx, ContractTemplateValues values, String reference);

    /**
     * Binario de emisión y cantidad de páginas.
     *
     * @author DarwinG
     */
    record Result(byte[] pdf, int pages) {
    }
}
