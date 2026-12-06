package pe.sotomayor.creditos.cash.application.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import pe.sotomayor.creditos.cash.domain.model.enumeration.CashTransactionKind;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Datos de un ingreso o egreso manual de efectivo.
 *
 * @author DarwinG
 */
public record RegisterCashTransactionRequest(
        @NotNull UUID requestId,
        @NotNull CashTransactionKind kind,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 200) String description
) {
}
