package pe.sotomayor.creditos.credit.application.dto.contract;

import com.fasterxml.jackson.annotation.JsonFormat;

import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Muestra los datos de la solicitud, los datos a completar y el historial documental.
 *
 * @author DarwinG
 */
public record ContractPreparationResponse(
        String applicationNumber,
        String customerName,
        String documentNumber,
        String vehicle,
        String currency,
        BigDecimal salePrice,
        BigDecimal downPayment,
        BigDecimal financedAmount,
        BigDecimal monthlyRate,
        int installmentCount,
        List<String> blockers,
        List<Input> inputs,
        List<Issue> issues) {

    /**
     * Dato complementario con su valor inicial y reglas de captura.
     */
    public record Input(String key,
                        String label,
                        String value,
                        boolean required,
                        String format) {
    }

    /**
     * Revision emitida con referencias, datos de captura y cronograma.
     */
    public record Issue(UUID code,
                        int revision,
                        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate debtDate,
                        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate assignmentDate,
                        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate firstDueDate,
                        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime issuedAt,
                        long issuedBy,
                        Map<String, String> fields,
                        List<Row> schedule,
                        List<Document> documents) {
    }

    /**
     * Vencimiento e importes que se imprimieron en el Anexo A.
     */
    public record Row(int number,
                      @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate dueDate,
                      BigDecimal principal,
                      BigDecimal interest,
                      BigDecimal amount,
                      BigDecimal outstandingPrincipal) {
    }

    /**
     * Version y estado de archivo de una pieza.
     */
    public record Document(ContractTemplateType type,
                           int templateVersion,
                           int pages,
                           String issuedSha256,
                           @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate signedOn,
                           @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime archivedAt,
                           Long archivedBy) {
    }
}
