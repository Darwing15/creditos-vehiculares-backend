package pe.sotomayor.creditos.settings.application.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import java.time.OffsetDateTime;

/**
 * Resultado publico del catalogo. Los binarios se entregan por rutas especificas.
 *
 * @author DarwinG
 */
public record ContractTemplateResponse(
        ContractTemplateType type,
        int version,
        String fileName,
        boolean active,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime uploadedAt,
        long uploadedBy,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime activatedAt,
        Long activatedBy) {
}
