package pe.sotomayor.creditos.payments.application.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Datos aportados al registrar un pago de cuota.
 *
 * @author DarwinG
 */
public record RegisterPaymentRequest(
        @NotNull UUID requestId,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotNull PaymentMethod method,
        @Size(max = 100) String reference
) {
}
