package pe.sotomayor.creditos.credit.application.dto.contract;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * Contiene las fechas pactadas, los datos complementarios y la revision observada al generar.
 *
 * @author DarwinG
 */
public record PrepareContractsRequest(
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate debtDate,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate assignmentDate,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate firstDueDate,
        UUID expectedIssueCode,
        @NotNull @Size(max = 20) Map<@Size(max = 40) String, @NotNull @Size(max = 300) String> fields) {
}
