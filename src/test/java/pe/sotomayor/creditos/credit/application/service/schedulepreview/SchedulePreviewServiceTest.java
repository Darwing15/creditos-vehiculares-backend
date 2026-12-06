package pe.sotomayor.creditos.credit.application.service.schedulepreview;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.credit.application.dto.creditapplication.response.CreditApplicationResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationUseCase;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.credit.domain.service.installment.DefaultInstallmentCalculator;
import pe.sotomayor.creditos.credit.domain.service.installment.DefaultInstallmentScheduleGenerator;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentTermsCalculator;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SchedulePreviewServiceTest {

    @Mock
    private GetCreditApplicationUseCase getApplication;
    private final DefaultInstallmentCalculator calculator = new DefaultInstallmentCalculator();
    private final InstallmentTermsCalculator terms = new InstallmentTermsCalculator(calculator);

    @Test
    void shouldMatchContractGeneratorWhenApplicationIsApproved() {

        /* Arrange */

        UUID code = createCode();
        when(getApplication.getByApplicationCode(code))
                .thenReturn(createApplication(CreditApplicationStatus.APPROVED));

        var service = new SchedulePreviewService(getApplication, terms);

        var dates = List.of(LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 2, 1),
                LocalDate.of(2027, 3, 1),
                LocalDate.of(2027, 4, 1),
                LocalDate.of(2027, 5, 1),
                LocalDate.of(2027, 6, 1)
        );
        var contractual = new DefaultInstallmentScheduleGenerator(calculator, terms)
                .generate(
                        new BigDecimal("5000.00"),
                        6,
                        new BigDecimal("1.80"),
                        dates,
                        1L);
        /* Act */

        var result = service.preview(code);

        /* Assert */

        assertThat(result.installments()).hasSize(6);
        for (int i = 0; i < 6; i++) {
            var preview = result.installments().get(i);
            var installment = contractual.get(i);
            assertThat(preview.principalAmount())
                    .isEqualByComparingTo(installment.getPrincipalAmount());
            assertThat(preview.interestAmount())
                    .isEqualByComparingTo(installment.getCompensatoryInterestAmount());
            assertThat(preview.amount()).isEqualByComparingTo(installment.getAmount());
            assertThat(preview.outstandingPrincipal())
                    .isEqualByComparingTo(installment.getOutstandingPrincipal());
        }
        assertThat(result.installments().get(5).amount())
                .isEqualByComparingTo("920.00");
        assertThat(result.totalInterest()).isEqualByComparingTo("540.00");
        assertThat(result.totalAmount()).isEqualByComparingTo("5540.00");
        verify(getApplication).getByApplicationCode(code);
        verifyNoMoreInteractions(getApplication);
    }

    @Test
    void shouldRejectPreviewWhenApplicationIsPending() {

        /* Arrange */

        UUID code = createCode();

        when(getApplication.getByApplicationCode(code))
                .thenReturn(createApplication(CreditApplicationStatus.PENDING));

        var service = new SchedulePreviewService(getApplication, terms);

        /* Act */

        Throwable throwable = catchThrowable(() -> service.preview(code));

        /* Assert */

        assertThat(throwable)
                .isInstanceOf(ConflictException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CREDIT_APPLICATION_PREVIEW_REQUIRES_APPROVAL);
        verify(getApplication).getByApplicationCode(code);
        verifyNoMoreInteractions(getApplication);
    }

    @Test
    void shouldPreserveNotFoundWhenApplicationIsNotVisible() {

        /* Arrange */

        UUID code = createCode();
        when(getApplication.getByApplicationCode(code))
                .thenThrow(new ResourceNotFoundException(
                        ErrorCode.CREDIT_APPLICATION_NOT_FOUND, "Not found"));

        var service = new SchedulePreviewService(getApplication, terms);

        /* Act */

        Throwable throwable = catchThrowable(() -> service.preview(code));

        /* Assert */

        assertThat(throwable)
                .isInstanceOf(ResourceNotFoundException.class);
        verify(getApplication).getByApplicationCode(code);
        verifyNoMoreInteractions(getApplication);
    }

    private UUID createCode() {
        return UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    }

    private CreditApplicationResponse createApplication(CreditApplicationStatus status) {
        return new CreditApplicationResponse(
                createCode(),
                "SOL-1",
                1L,
                2L,
                3L,
                FinancingCurrency.PEN,
                new BigDecimal("6500.00"),
                new BigDecimal("1500.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("1.80"),
                6,
                status,
                null,
                null,
                null
        );
    }
}
