package pe.sotomayor.creditos.reports.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Datos de un pago aplicado y su sede de origen, sin referencias bancarias ni datos de contacto.
 *
 * @author DarwinG
 */
public record DashboardPayment(
        UUID code,
        String branchName,
        String customerName,
        String creditNumber,
        int installmentNumber,
        FinancingCurrency currency,
        BigDecimal amount,
        PaymentMethod method,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime paidAt
) {
}
