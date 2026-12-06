package pe.sotomayor.creditos.cash.application.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Datos de apertura de caja.
 *
 * @author DarwinG
 */
public record OpenCashSessionRequest(
        @NotNull UUID requestId,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal amount
) {
}
