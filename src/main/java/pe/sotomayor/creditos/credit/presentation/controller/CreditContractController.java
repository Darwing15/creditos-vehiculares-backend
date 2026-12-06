package pe.sotomayor.creditos.credit.presentation.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.multipart.MultipartFile;

import pe.sotomayor.creditos.credit.application.dto.contract.ContractPreparationResponse;
import pe.sotomayor.creditos.credit.application.dto.contract.PrepareContractsRequest;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.CreditContractUseCase;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/**
 * Expone la preparacion, la descarga y el archivo de contratos por solicitud.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/credit-applications/{applicationCode}/contracts")
@RequiredArgsConstructor
public class CreditContractController {
    private final CreditContractUseCase contracts;

    @GetMapping
    public ContractPreparationResponse get(@PathVariable UUID applicationCode) {
        return contracts.get(applicationCode);
    }

    @PostMapping("/issues")
    @ResponseStatus(HttpStatus.CREATED)
    public ContractPreparationResponse.Issue issue(@PathVariable UUID applicationCode,
                                                   @Valid @RequestBody PrepareContractsRequest request) {
        return contracts.issue(applicationCode, request);
    }

    /**
     * Registra el PDF verificado por el operador para una revision y un instrumento.
     */
    @PutMapping(path = "/issues/{issueCode}/{type}/signed", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ContractPreparationResponse.Issue archive(@PathVariable UUID applicationCode,
                                                     @PathVariable UUID issueCode,
                                                     @PathVariable ContractTemplateType type,
                                                     @RequestParam("signedOn") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate signedOn,
                                                     @RequestParam("confirmed") boolean confirmed,
                                                     @RequestPart(value = "file", required = false) MultipartFile file) throws IOException {
        if (file == null || file.isEmpty() || file.getSize() > CreditContractUseCase.MAX_PDF_BYTES) {
            throw new ValidationException(ErrorCode.CREDIT_CONTRACT_PDF_INVALID, "The signed PDF file is required");
        }
        return contracts.archive(applicationCode, issueCode, type, signedOn, confirmed, file.getBytes());
    }

    /**
     * Descarga la copia emitida o archivada segun la revision solicitada.
     */
    @GetMapping(path = "/issues/{issueCode}/{type}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> download(@PathVariable UUID applicationCode,
                                           @PathVariable UUID issueCode,
                                           @PathVariable ContractTemplateType type,
                                           @RequestParam(defaultValue = "false") boolean signed) {

        String name = type.name().toLowerCase(Locale.ROOT) + "-" + issueCode + (signed ? "-firmado.pdf" : ".pdf");

        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(contracts.download(applicationCode, issueCode, type, signed));
    }
}
