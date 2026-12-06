package pe.sotomayor.creditos.credit.application.service.schedulepreview;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.SchedulePreviewResponse;
import pe.sotomayor.creditos.credit.application.dto.schedulepreview.SchedulePreviewResponse.InstallmentPreview;

import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationUseCase;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.PreviewScheduleUseCase;

import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentTermsCalculator;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Calcula una propuesta de distribucion con los terminos guardados en la solicitud.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SchedulePreviewService implements PreviewScheduleUseCase {
    private final GetCreditApplicationUseCase getApplication;
    private final InstallmentTermsCalculator termsCalculator;

    /**
     * Consulta la solicitud dentro de la sucursal autenticada y calcula una vista no contractual.
     *
     * @param code codigo publico de una solicitud aprobada
     * @return distribucion de capital e interes sin fechas ni persistencia
     * @throws ConflictException si la solicitud no esta aprobada
     */
    @Override
    public SchedulePreviewResponse preview(UUID code) {

        var application = getApplication.getByApplicationCode(code);

        if (application.status() != CreditApplicationStatus.APPROVED) {
            throw new ConflictException(ErrorCode.CREDIT_APPLICATION_PREVIEW_REQUIRES_APPROVAL,
                    "Schedule preview requires an approved application");
        }
        int count = application.installmentCount();

        var terms = termsCalculator.calculate(
                application.financedAmount(),
                count,
                application.compensatoryInterestRate());

        BigDecimal outstanding = application.financedAmount();

        List<InstallmentPreview> installments = new ArrayList<>();

        for (int number = 1; number <= count; number++) {
            BigDecimal principal = number == count ? terms.lastPrincipal() : terms.regularPrincipal();
            outstanding = outstanding.subtract(principal);
            installments.add(new InstallmentPreview(number, principal, terms.monthlyInterest(),
                    principal.add(terms.monthlyInterest()), outstanding));
        }

        BigDecimal totalInterest = terms.monthlyInterest().multiply(BigDecimal.valueOf(count));

        return new SchedulePreviewResponse(
                application.applicationCode(),
                application.applicationNumber(),
                application.currency(),
                application.financedAmount(),
                application.compensatoryInterestRate(),
                totalInterest,
                application.financedAmount()
                        .add(totalInterest), List.copyOf(installments)
        );
    }
}
