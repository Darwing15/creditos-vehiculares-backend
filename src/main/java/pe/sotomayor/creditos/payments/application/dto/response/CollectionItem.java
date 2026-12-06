package pe.sotomayor.creditos.payments.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Cuota con saldo que vencio o vence en la fecha de consulta.
 *
 * @author DarwinG
 */
public record CollectionItem(
        UUID creditCode,
        String creditNumber,
        int installmentNumber,
        String customerName,
        String phone,
        FinancingCurrency currency,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate dueDate,
        BigDecimal balance,
        int daysOverdue) {
}
