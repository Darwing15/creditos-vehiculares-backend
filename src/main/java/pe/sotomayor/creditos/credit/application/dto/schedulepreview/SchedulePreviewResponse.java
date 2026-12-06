package pe.sotomayor.creditos.credit.application.dto.schedulepreview;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

/**
 * Distribucion referencial de una solicitud aprobada, sin fechas ni deuda.
 *
 * @param applicationCode          identificador publico de la solicitud
 * @param applicationNumber        numero visible de la solicitud
 * @param currency                 moneda registrada
 * @param financedAmount           capital financiado registrado
 * @param compensatoryInterestRate tasa mensual registrada, expresada como porcentaje
 * @param totalInterest            suma de intereses compensatorios estimados
 * @param totalAmount              suma de capital e intereses estimados, sin otros cargos
 * @param installments             distribucion estimada por cuota
 * @author DarwinG
 */
public record SchedulePreviewResponse(
        UUID applicationCode,
        String applicationNumber,
        FinancingCurrency currency,
        BigDecimal financedAmount,
        BigDecimal compensatoryInterestRate,
        BigDecimal totalInterest,
        BigDecimal totalAmount,
        List<InstallmentPreview> installments) {

    /**
     * Composicion estimada de una cuota.
     *
     * @param number               numero de cuota
     * @param principalAmount      capital asignado
     * @param interestAmount       interes compensatorio estimado
     * @param amount               suma de capital e interes
     * @param outstandingPrincipal capital pendiente despues de la cuota
     */
    public record InstallmentPreview(
            int number,
            BigDecimal principalAmount,
            BigDecimal interestAmount,
            BigDecimal amount,
            BigDecimal outstandingPrincipal) {
    }
}
