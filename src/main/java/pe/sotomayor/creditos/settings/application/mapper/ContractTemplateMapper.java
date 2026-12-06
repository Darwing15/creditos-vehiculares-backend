package pe.sotomayor.creditos.settings.application.mapper;

import org.mapstruct.Mapper;

import pe.sotomayor.creditos.settings.application.dto.ContractTemplateResponse;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateVersion;

/**
 * Convierte los metadatos persistidos al resultado del caso de uso.
 *
 * @author DarwinG
 */
@Mapper(componentModel = "spring")
public interface ContractTemplateMapper {

    ContractTemplateResponse toResponse(ContractTemplateVersion version);
}
