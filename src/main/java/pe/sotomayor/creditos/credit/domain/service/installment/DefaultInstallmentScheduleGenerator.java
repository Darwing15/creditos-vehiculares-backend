package pe.sotomayor.creditos.credit.domain.service.installment;

import org.springframework.stereotype.Service;

import pe.sotomayor.creditos.credit.domain.model.entity.Installment;
import pe.sotomayor.creditos.credit.domain.model.valueobject.PlannedInstallment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementacion predeterminada para la generacion
 * del cronograma contractual de cuotas.
 *
 * @author DarwinG
 */
@Service
public class DefaultInstallmentScheduleGenerator
        implements InstallmentScheduleGenerator {

    private final InstallmentCalculator calculator;
    private final InstallmentTermsCalculator termsCalculator;

    public DefaultInstallmentScheduleGenerator(
            InstallmentCalculator calculator,
            InstallmentTermsCalculator termsCalculator) {

        this.calculator = calculator;
        this.termsCalculator = termsCalculator;
    }

    @Override
    public List<Installment> generate(
            BigDecimal financedAmount,
            int installmentCount,
            BigDecimal compensatoryInterestRate,
            List<LocalDate> dueDates,
            Long creditId) {

        var installments = new ArrayList<Installment>();

        for (var row : plan(financedAmount, installmentCount, compensatoryInterestRate, dueDates)) {
            installments.add(Installment.create(row.number(), row.dueDate(), row.principal(),
                    row.interest(), row.outstandingPrincipal(), creditId));
        }
        return installments;
    }

    @Override
    public List<PlannedInstallment> plan(BigDecimal financedAmount, int installmentCount,
                                         BigDecimal compensatoryInterestRate, List<LocalDate> dueDates) {

        if (dueDates.size() != installmentCount) {
            throw new IllegalArgumentException(
                    "Due date count must match installment count"
            );
        }

        var terms = termsCalculator.calculate(
                financedAmount, installmentCount, compensatoryInterestRate);
        BigDecimal monthlyCompensatoryInterestAmount = terms.monthlyInterest();
        BigDecimal regularPrincipalAmount = terms.regularPrincipal();
        BigDecimal lastPrincipalAmount = terms.lastPrincipal();

        List<PlannedInstallment> installments = new ArrayList<>();

        BigDecimal currentOutstandingPrincipal =
                financedAmount;

        for (int index = 0;
             index < installmentCount;
             index++) {

            boolean lastInstallment =
                    index == installmentCount - 1;

            BigDecimal principalAmount =
                    lastInstallment
                            ? lastPrincipalAmount
                            : regularPrincipalAmount;

            BigDecimal outstandingPrincipal =
                    calculator.calculateOutstandingPrincipal(
                            currentOutstandingPrincipal,
                            principalAmount
                    );

            installments.add(new PlannedInstallment(index + 1, dueDates.get(index), principalAmount,
                    monthlyCompensatoryInterestAmount, outstandingPrincipal));

            currentOutstandingPrincipal =
                    outstandingPrincipal;
        }

        return installments;
    }
}
