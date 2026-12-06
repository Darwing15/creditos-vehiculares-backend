package pe.sotomayor.creditos.cash.application.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Arqueo con el monto contado y el numero de movimientos revisados.
 *
 * @author DarwinG
 */
public record CloseCashSessionRequest(
        @NotNull UUID requestId,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotNull @PositiveOrZero Long movementCount
) {
}
