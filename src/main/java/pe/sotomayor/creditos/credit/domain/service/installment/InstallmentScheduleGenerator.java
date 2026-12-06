package pe.sotomayor.creditos.credit.domain.service.installment;

import pe.sotomayor.creditos.credit.domain.model.entity.Installment;
import pe.sotomayor.creditos.credit.domain.model.valueobject.PlannedInstallment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Define la generacion del cronograma contractual
 * de cuotas de un credito.
 *
 * @author DarwinG
 */
public interface InstallmentScheduleGenerator {

    /**
     * Calcula el cronograma sin crear entidades asociadas a un credito.
     */
    List<PlannedInstallment> plan(BigDecimal financedAmount, int installmentCount,
                                  BigDecimal compensatoryInterestRate, List<LocalDate> dueDates);

    /**
     * Genera las cuotas contractuales correspondientes a un credito.
     *
     * @param financedAmount           monto financiado
     * @param installmentCount         numero total de cuotas
     * @param compensatoryInterestRate tasa compensatoria mensual expresada en porcentaje
     * @param dueDates                 fechas de vencimiento previamente resueltas
     * @param creditId                 identificador interno del crédito
     * @return cronograma contractual generado
     */
    List<Installment> generate(
            BigDecimal financedAmount,
            int installmentCount,
            BigDecimal compensatoryInterestRate,
            List<LocalDate> dueDates,
            Long creditId
    );
}
