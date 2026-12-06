package pe.sotomayor.creditos.credit.application.dto.schedulepreview;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

/**
 * Credito y cuotas guardados, sin informacion de pagos o mora acumulada.
 *
 * @param creditCode               identificador publico
 * @param creditNumber             numero comercial
 * @param applicationCode          solicitud de origen
 * @param currency                 moneda contractual
 * @param financedAmount           capital financiado
 * @param compensatoryInterestRate tasa compensatoria mensual
 * @param moratoryInterestRate     tasa moratoria diaria registrada
 * @param contractSignedAt         instante de firma declarado
 * @param status                   estado persistido del credito
 * @param installments             cuotas guardadas en orden contractual
 * @author DarwinG
 */
public record FormalizedCreditResponse(
        UUID creditCode,
        String creditNumber,
        UUID applicationCode,
        FinancingCurrency currency,
        BigDecimal financedAmount,
        BigDecimal compensatoryInterestRate,
        BigDecimal moratoryInterestRate,
        @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime contractSignedAt,
        CreditStatus status,
        List<InstallmentResponse> installments) {

    /**
     * Cuota guardada sin calculo de mora.
     *
     * @param number               numero de cuota
     * @param dueDate              fecha de vencimiento
     * @param principalAmount      capital
     * @param interestAmount       interes compensatorio
     * @param amount               importe contractual
     * @param outstandingPrincipal capital pendiente despues de la cuota
     * @param balance              saldo contractual de la cuota
     */
    public record InstallmentResponse(
            int number,
            @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate dueDate,
            BigDecimal principalAmount,
            BigDecimal interestAmount,
            BigDecimal amount,
            BigDecimal outstandingPrincipal,
            BigDecimal balance) {
    }
}
