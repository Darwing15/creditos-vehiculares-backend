package pe.sotomayor.creditos.payments.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Confirmacion del pago y saldo contractual al momento de aplicarlo.
 *
 * @author DarwinG
 */
public record PaymentResponse(
        UUID code,
        BigDecimal amount,
        BigDecimal balanceAfter,
        FinancingCurrency currency,
        PaymentMethod method,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime paidAt) {
}
