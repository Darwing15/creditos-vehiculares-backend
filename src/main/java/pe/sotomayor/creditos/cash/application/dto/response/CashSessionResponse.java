package pe.sotomayor.creditos.cash.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Resume el saldo y el arqueo de una sesion.
 *
 * @author DarwinG
 */
public record CashSessionResponse(
        long id,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime openedAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime closedAt,
        BigDecimal openingAmount,
        BigDecimal income,
        BigDecimal expense,
        BigDecimal expectedAmount,
        BigDecimal countedAmount,
        BigDecimal difference,
        long movementCount
) {
}
