package pe.sotomayor.creditos.settings.infrastructure.document;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import pe.sotomayor.creditos.settings.application.port.ContractTemplatePdf;
import pe.sotomayor.creditos.settings.application.port.ContractTemplatePreview;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

/**
 * Genera la muestra administrativa con valores ficticios y una marca de prueba.
 *
 * @author DarwinG
 */
@Component
@RequiredArgsConstructor
public class LibreOfficeContractTemplatePreview implements ContractTemplatePreview {
    private static final String SAMPLE_LABEL = "MUESTRA - SIN VALIDEZ";

    private final ContractTemplatePdf renderer;

    @Override
    public byte[] render(ContractTemplateType type, byte[] original) {
        return renderer.render(original, ContractSample.forType(type), SAMPLE_LABEL).pdf();
    }
}
