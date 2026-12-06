package pe.sotomayor.creditos.settings.domain.model;

import java.time.OffsetDateTime;

/**
 * Metadatos de una version de plantilla y su ultima activacion registrada.
 *
 * @author DarwinG
 */
public record ContractTemplateVersion(
        ContractTemplateType type,
        int version,
        String fileName,
        boolean active,
        OffsetDateTime uploadedAt,
        long uploadedBy,
        OffsetDateTime activatedAt,
        Long activatedBy) {
}
