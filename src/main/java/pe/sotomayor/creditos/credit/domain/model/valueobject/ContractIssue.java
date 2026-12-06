package pe.sotomayor.creditos.credit.domain.model.valueobject;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateValues;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Emision documental de una solicitud aprobada con sus fuentes y archivos auditables.
 *
 * @author DarwinG
 */
public record ContractIssue(
        UUID code,
        int revision,
        LocalDate debtDate,
        LocalDate assignmentDate,
        LocalDate firstDueDate,
        OffsetDateTime issuedAt,
        long issuedBy,
        Snapshot snapshot,
        List<Document> documents) {

    /**
     * Condiciones y valores impresos que identifican esta revision.
     *
     * @author DarwinG
     */
    public record Snapshot(
            BigDecimal salePrice,
            BigDecimal downPayment,
            BigDecimal financedAmount,
            BigDecimal monthlyRate,
            List<PlannedInstallment> schedule,
            Map<String, String> supplemental,
            ContractTemplateValues debt,
            ContractTemplateValues assignment) {
    }

    /**
     * Metadatos de una pieza emitida y de su copia firmada, si se archivó.
     *
     * @author DarwinG
     */
    public record Document(
            ContractTemplateType type,
            int templateVersion,
            int pages,
            String issuedSha256,
            LocalDate signedOn,
            OffsetDateTime archivedAt,
            Long archivedBy) {
    }

    /**
     * PDF preparado para persistir junto con la versión del Word utilizada.
     *
     * @author DarwinG
     */
    public record IssuedFile(
            ContractTemplateType type,
            int templateVersion,
            int pages,
            byte[] pdf) {
    }

    /**
     * Datos de la carga del PDF firmado ya validado.
     *
     * @author DarwinG
     */
    public record SignedFile(
            LocalDate signedOn,
            long actor,
            byte[] pdf) {
    }
}
