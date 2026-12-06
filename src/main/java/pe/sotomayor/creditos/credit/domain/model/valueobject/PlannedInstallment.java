package pe.sotomayor.creditos.credit.domain.model.valueobject;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fila contractual de un cronograma antes de asignarle un credito.
 *
 * @author DarwinG
 */
public record PlannedInstallment(
        int number,
        LocalDate dueDate,
        BigDecimal principal,
        BigDecimal interest,
        BigDecimal outstandingPrincipal) {

    /**
     * Importe exigible de la cuota.
     */
    public BigDecimal amount() {
        return principal.add(interest);
    }
}
