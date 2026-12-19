package pe.sotomayor.creditos.payments.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Avisos de cuotas pendientes desde hoy hasta siete dias despues en hora de Lima.
 *
 * @author DarwinG
 */
public record UpcomingPage(
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate date,
        List<Notice> items,
        long totalElements) {

    /**
     * Datos de lectura para la campana, sin informacion de contacto ni acciones de pago.
     *
     */
    public record Notice(
            String customerName,
            String creditNumber,
            int installmentNumber,
            @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate dueDate,
            FinancingCurrency currency,
            BigDecimal balance) {
    }
}
