package pe.sotomayor.creditos.settings.presentation.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.multipart.MultipartFile;

import pe.sotomayor.creditos.settings.application.dto.ActivateContractTemplateRequest;
import pe.sotomayor.creditos.settings.application.dto.ContractTemplateResponse;
import pe.sotomayor.creditos.settings.application.usecase.ContractTemplateUseCase;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.io.IOException;
import java.util.List;

/**
 * Expone el catalogo de plantillas y su vista previa para Configuracion.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/settings/contract-templates")
@RequiredArgsConstructor
public class ContractTemplateController {

    private final ContractTemplateUseCase templates;

    @GetMapping("/{type}")
    public List<ContractTemplateResponse> list(@PathVariable ContractTemplateType type) {
        return templates.list(type);
    }

    /**
     * Recibe un Word .docx en la parte multipart file.
     */
    @PostMapping(path = "/{type}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ContractTemplateResponse upload(
            @PathVariable ContractTemplateType type,
            @RequestPart(value = "file", required = false) MultipartFile file) throws IOException {
        if (file == null || file.getSize() > 1024 * 1024) {
            throw new ValidationException(ErrorCode.CONTRACT_TEMPLATE_INVALID, "A Word file of up to 1 MiB is required");
        }
        return templates.upload(type, file.getOriginalFilename(), file.getBytes());
    }

    /**
     * Devuelve la simulacion PDF almacenada con la plantilla.
     */
    @GetMapping(path = "/{type}/{version}/preview", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> preview(
            @PathVariable ContractTemplateType type,
            @PathVariable int version) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename("muestra-contrato-v" + version + ".pdf")
                                .build().toString())
                .body(templates.preview(type, version));
    }

    @PutMapping("/{type}/{version}/activation")
    public ContractTemplateResponse activate(
            @PathVariable ContractTemplateType type,
            @PathVariable int version,
            @Valid @RequestBody ActivateContractTemplateRequest request) {
        return templates.activate(type, version, request.expectedActiveVersion());
    }
}
