package pe.sotomayor.creditos.cash.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Movimiento presentado en el historial de caja.
 *
 * @author DarwinG
 */
public record CashTransactionResponse(
        long id,
        CashTransactionKind kind,
        BigDecimal amount,
        String description,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime recordedAt
) {
}
