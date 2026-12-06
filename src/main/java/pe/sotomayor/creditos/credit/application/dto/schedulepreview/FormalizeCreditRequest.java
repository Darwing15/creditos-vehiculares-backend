package pe.sotomayor.creditos.credit.application.dto.schedulepreview;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Declaracion del operador para formalizar una solicitud en el entorno de prueba.
 *
 * @param contractSignedAt        instante de firma declarado, con zona horaria
 * @param firstDueDate            primera fecha elegida para el cronograma
 * @param signedContractConfirmed confirmacion explicita de firma
 * @author DarwinG
 */
public record FormalizeCreditRequest(
        @NotNull OffsetDateTime contractSignedAt,
        @NotNull LocalDate firstDueDate,
        @AssertTrue boolean signedContractConfirmed) {
}
