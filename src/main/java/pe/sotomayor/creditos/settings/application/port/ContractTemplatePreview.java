package pe.sotomayor.creditos.settings.application.port;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

/**
 * Valida el formato de la plantilla y genera una muestra PDF con datos ficticios.
 *
 * @author DarwinG
 */
public interface ContractTemplatePreview {

    byte[] render(ContractTemplateType type, byte[] docx);
}
