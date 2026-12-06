package pe.sotomayor.creditos.settings.application.usecase;

import pe.sotomayor.creditos.settings.application.dto.ContractTemplateResponse;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import java.util.List;

/**
 * Administra el catalogo global de versiones de los contratos.
 *
 * @author DarwinG
 */
public interface ContractTemplateUseCase {

    List<ContractTemplateResponse> list(ContractTemplateType type);

    /**
     * Carga una plantilla y conserva su PDF de prueba si la validacion finaliza.
     */
    ContractTemplateResponse upload(ContractTemplateType type, String fileName, byte[] docx);

    byte[] preview(ContractTemplateType type, int version);

    /**
     * Activa la version elegida si el catalogo conserva la version activa observada.
     */
    ContractTemplateResponse activate(ContractTemplateType type, int version, int expectedActiveVersion);
}
