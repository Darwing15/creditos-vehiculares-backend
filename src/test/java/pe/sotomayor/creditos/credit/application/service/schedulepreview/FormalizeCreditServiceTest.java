package pe.sotomayor.creditos.credit.application.service.schedulepreview;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizeCreditRequest;
import pe.sotomayor.creditos.credit.domain.model.entity.CreditApplication;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.credit.domain.repository.CreditApplicationRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.credit.domain.repository.InstallmentRepository;
import pe.sotomayor.creditos.credit.domain.service.credit.CreditCodeGenerator;
import pe.sotomayor.creditos.credit.domain.service.credit.CreditNumberGenerator;
import pe.sotomayor.creditos.credit.domain.service.installment.BusinessDayCalendar;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentDueDateGenerator;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentScheduleGenerator;

import pe.sotomayor.creditos.customers.domain.repository.CustomerRepository;

import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import pe.sotomayor.creditos.vehicles.domain.repository.VehicleRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FormalizeCreditServiceTest {
    @Mock
    private CreditApplicationRepository applications;
    @Mock
    private CreditRepository credits;
    @Mock
    private InstallmentRepository installments;
    @Mock
    private CustomerRepository customers;
    @Mock
    private VehicleRepository vehicles;
    @Mock
    private CurrentBranchProvider branchProvider;
    @Mock
    private CreditCodeGenerator codeGenerator;
    @Mock
    private CreditNumberGenerator numberGenerator;
    @Mock
    private BusinessDayCalendar calendar;
    @Mock
    private InstallmentDueDateGenerator dueDateGenerator;
    @Mock
    private InstallmentScheduleGenerator scheduleGenerator;
    @Mock
    private Clock clock;
    @InjectMocks
    private FormalizeCreditService service;

    @Test
    void shouldRejectPendingApplicationBeforeCreatingCredit() {

        /* Arrange */

        UUID code = createCode();
        when(branchProvider.getCurrentBranchId()).thenReturn(1L);
        when(applications.findByApplicationCodeAndBranchIdForUpdate(code, 1L))
                .thenReturn(Optional.of(createApplication()));

        /* Act */

        Throwable throwable = catchThrowable(() -> service.formalize(code, createRequest()));

        /* Assert */

        assertThat(throwable)
                .isInstanceOf(ConflictException.class);
        verify(branchProvider).getCurrentBranchId();
        verify(applications).findByApplicationCodeAndBranchIdForUpdate(code, 1L);
        verifyNoMoreInteractions(branchProvider, applications);
        verifyNoInteractions(credits, installments, customers, vehicles, codeGenerator, numberGenerator,
                calendar, dueDateGenerator, scheduleGenerator, clock);
    }

    @Test
    void shouldRejectSecondFormalizationBeforeCreatingCredit() {

        /* Arrange */

        UUID code = createCode();

        var application = createApprovedApplication();
        when(branchProvider.getCurrentBranchId()).thenReturn(1L);
        when(applications.findByApplicationCodeAndBranchIdForUpdate(code, 1L))
                .thenReturn(Optional.of(application));
        when(credits.existsIncludingDeleted(10L)).thenReturn(true);

        /* Act */

        Throwable throwable = catchThrowable(() -> service.formalize(code, createRequest()));

        /* Assert */

        assertThat(throwable)
                .isInstanceOf(ConflictException.class);

        verify(branchProvider).getCurrentBranchId();
        verify(applications).findByApplicationCodeAndBranchIdForUpdate(code, 1L);
        verify(credits).existsIncludingDeleted(10L);
        verifyNoMoreInteractions(branchProvider, applications, credits);
        verifyNoInteractions(installments, customers, vehicles, codeGenerator, numberGenerator,
                calendar, dueDateGenerator, scheduleGenerator, clock);
    }

    @Test
    void shouldRejectFutureSignatureWhenFormalizing() {

        /* Arrange */

        UUID code = createCode();

        when(branchProvider.getCurrentBranchId()).thenReturn(1L);
        when(applications.findByApplicationCodeAndBranchIdForUpdate(code, 1L))
                .thenReturn(Optional.of(createApprovedApplication()));
        when(credits.existsIncludingDeleted(10L)).thenReturn(false);
        when(clock.instant()).thenReturn(Instant.parse("2024-01-01T00:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);

        /* Act */

        Throwable throwable = catchThrowable(() -> service.formalize(code, createRequest()));

        /* Assert */

        assertThat(throwable)
                .isInstanceOf(ValidationException.class);
        verify(branchProvider).getCurrentBranchId();
        verify(applications).findByApplicationCodeAndBranchIdForUpdate(code, 1L);
        verify(credits).existsIncludingDeleted(10L);
        verify(clock).instant();
        verify(clock).getZone();
        verifyNoMoreInteractions(branchProvider, applications, credits, clock);
        verifyNoInteractions(installments, customers, vehicles, codeGenerator, numberGenerator,
                calendar, dueDateGenerator, scheduleGenerator);
    }

    private UUID createCode() {
        return UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    }

    private CreditApplication createApplication() {
        var application = CreditApplication.create(
                createCode(),
                "SOL-1",
                FinancingCurrency.PEN,
                new BigDecimal("6500.00"),
                new BigDecimal("1500.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("1.80"),
                6,
                2L,
                3L,
                1L);
        application.setId(10L);

        return application;
    }

    private CreditApplication createApprovedApplication() {
        var application = createApplication();
        application.approve(
                OffsetDateTime.parse("2024-01-01T00:00:00Z"), 1L);
        return application;
    }

    private FormalizeCreditRequest createRequest() {
        return new FormalizeCreditRequest(
                OffsetDateTime.parse("2025-01-15T15:00:00Z"),
                LocalDate.of(2025, 2, 15),
                true);
    }
}
