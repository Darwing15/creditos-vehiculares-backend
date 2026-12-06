package pe.sotomayor.creditos.settings.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import pe.sotomayor.creditos.settings.application.dto.ContractTemplateResponse;
import pe.sotomayor.creditos.settings.application.mapper.ContractTemplateMapper;
import pe.sotomayor.creditos.settings.application.port.ContractTemplatePreview;
import pe.sotomayor.creditos.settings.application.usecase.ContractTemplateUseCase;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.settings.domain.repository.ContractTemplateRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.util.List;
import java.util.Locale;

/**
 * Valida una carga, genera su muestra y delega su almacenamiento y activacion.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class ContractTemplateService implements ContractTemplateUseCase {

    /**
     * Tamanio maximo del Word antes de procesar su contenido.
     */
    public static final int MAX_DOCX_BYTES = 1024 * 1024;

    private final ContractTemplateRepository repository;
    private final ContractTemplatePreview renderer;
    private final ContractTemplateMapper mapper;
    private final CurrentUserProvider currentUser;

    @Override
    public List<ContractTemplateResponse> list(ContractTemplateType type) {
        return repository.list(type).stream().map(mapper::toResponse).toList();
    }

    @Override
    public ContractTemplateResponse upload(ContractTemplateType type, String fileName, byte[] docx) {
        if (fileName == null || fileName.length() > 180 || fileName.contains("/") || fileName.contains("\\")
                || !fileName.toLowerCase(Locale.ROOT).endsWith(".docx")
                || fileName.codePoints().anyMatch(Character::isISOControl)
                || docx.length == 0 || docx.length > MAX_DOCX_BYTES) {
            throw new ValidationException(ErrorCode.CONTRACT_TEMPLATE_INVALID, "Invalid DOCX file");
        }

        long actor = currentUser.getCurrentUserId();
        byte[] pdf = renderer.render(type, docx);
        return mapper.toResponse(repository.save(type, fileName, docx, pdf, actor));
    }

    @Override
    public byte[] preview(ContractTemplateType type, int version) {
        return repository.findPreview(type, version).orElseThrow(() ->
                new ResourceNotFoundException(ErrorCode.RESOURCE_NOT_FOUND, "Contract template version not found"));
    }

    @Override
    public ContractTemplateResponse activate(ContractTemplateType type, int version, int expectedActiveVersion) {
        return mapper.toResponse(repository.activate(type, version, expectedActiveVersion,
                currentUser.getCurrentUserId()));
    }
}
