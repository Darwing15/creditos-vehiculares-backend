package pe.sotomayor.creditos.credit.application.service.schedulepreview;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizeCreditRequest;
import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizedCreditResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.FormalizeCreditUseCase;

import pe.sotomayor.creditos.credit.domain.model.entity.Credit;
import pe.sotomayor.creditos.credit.domain.service.CreditMoratoryPolicy;
import pe.sotomayor.creditos.credit.domain.model.entity.CreditApplication;
import pe.sotomayor.creditos.credit.domain.model.entity.Installment;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;

import pe.sotomayor.creditos.credit.domain.repository.CreditApplicationRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.credit.domain.repository.InstallmentRepository;

import pe.sotomayor.creditos.credit.domain.service.credit.CreditCodeGenerator;
import pe.sotomayor.creditos.credit.domain.service.credit.CreditNumberGenerator;
import pe.sotomayor.creditos.credit.domain.service.installment.BusinessDayCalendar;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentDueDateGenerator;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentScheduleGenerator;

import pe.sotomayor.creditos.customers.domain.repository.CustomerRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import pe.sotomayor.creditos.vehicles.domain.repository.VehicleRepository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Formalizacion transaccional de prueba con calendario sin feriados y mora provisional.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class FormalizeCreditService implements FormalizeCreditUseCase {

    private final CreditApplicationRepository applications;
    private final CreditRepository credits;
    private final InstallmentRepository installments;
    private final CustomerRepository customers;
    private final VehicleRepository vehicles;
    private final CurrentBranchProvider branchProvider;
    private final CreditCodeGenerator codeGenerator;
    private final CreditNumberGenerator numberGenerator;
    private final BusinessDayCalendar calendar;
    private final InstallmentDueDateGenerator dueDateGenerator;
    private final InstallmentScheduleGenerator scheduleGenerator;
    private final Clock clock;

    /**
     * {@inheritDoc} La solicitud y el vehiculo se bloquean en ese orden.
     */
    @Override
    @Transactional
    public FormalizedCreditResponse formalize(
            UUID code,
            FormalizeCreditRequest request) {

        Long branch = branchProvider.getCurrentBranchId();

        CreditApplication application = applications
                .findByApplicationCodeAndBranchIdForUpdate(code, branch)
                .orElseThrow(() -> notFound());

        if (application.getStatus() != CreditApplicationStatus.APPROVED) {
            throw new ConflictException(ErrorCode.CREDIT_APPLICATION_PREVIEW_REQUIRES_APPROVAL,
                    "Application is not approved");
        }

        if (credits.existsIncludingDeleted(application.getId())) {
            throw new ConflictException(ErrorCode.CREDIT_APPLICATION_ALREADY_FORMALIZED,
                    "Application already formalized");
        }

        if (!request.signedContractConfirmed()
                || request.contractSignedAt() == null
                || request.firstDueDate() == null
                || request.contractSignedAt().isAfter(OffsetDateTime.now(clock))
                || !request.firstDueDate().isAfter(request.contractSignedAt()
                .atZoneSameInstant(ZoneId.of("America/Lima")).toLocalDate())
                || !calendar.isBusinessDay(request.firstDueDate(), Set.of())) {
            throw new ValidationException(ErrorCode.CREDIT_FORMALIZATION_INVALID_DATES,
                    "Invalid signature or first due date");
        }

        customers.findByIdAndBranchIdAndActiveTrue(
                        application.getCustomerId(), branch)
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorCode.CUSTOMER_NOT_FOUND,
                                "Active customer not found"));

        var vehicle = vehicles
                .findByIdAndBranchIdForUpdate(application.getVehicleId(), branch)
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorCode.VEHICLE_NOT_FOUND,
                                "Vehicle not found"));

        vehicle.sellReservedUnit();

        var dates = dueDateGenerator.generate(
                request.firstDueDate(),
                application.getInstallmentCount(),
                Set.of());

        Credit credit = credits.save(
                Credit.formalize(application,
                        codeGenerator.generate(),
                        numberGenerator.generate(),
                        request.contractSignedAt(),
                        CreditMoratoryPolicy.PROVISIONAL_DAILY_RATE));

        List<Installment> schedule = scheduleGenerator.generate(
                credit.getFinancedAmount(),
                credit.getInstallmentCount(),
                credit.getCompensatoryInterestRate(),
                dates,
                credit.getId());

        installments.saveAll(schedule);
        vehicles.save(vehicle);

        return response(code, credit, schedule);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public FormalizedCreditResponse get(UUID code) {

        Long branch = branchProvider.getCurrentBranchId();

        var application = applications
                .findByApplicationCodeAndBranchId(code, branch)
                .orElseThrow(() -> notFound());

        var credit = credits
                .findByCreditApplicationIdAndBranchId(application.getId(), branch)
                .orElseThrow(
                        () -> new ResourceNotFoundException(ErrorCode.CREDIT_NOT_FOUND,
                                "Credit not found"));

        return response(
                code,
                credit,
                installments
                        .findAllByCreditIdOrderByInstallmentNumberAsc(credit.getId()));
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(ErrorCode.CREDIT_APPLICATION_NOT_FOUND,
                "Application not found");
    }

    private FormalizedCreditResponse response(
            UUID code,
            Credit credit,
            List<Installment> rows) {

        var result = rows.stream().map(
                row -> new FormalizedCreditResponse.InstallmentResponse(
                        row.getInstallmentNumber(),
                        row.getDueDate(),
                        row.getPrincipalAmount(),
                        row.getCompensatoryInterestAmount(),
                        row.getAmount(),
                        row.getOutstandingPrincipal(),
                        row.getBalance())).toList();

        return new FormalizedCreditResponse(
                credit.getCreditCode(),
                credit.getCreditNumber(),
                code,
                credit.getCurrency(),
                credit.getFinancedAmount(),
                credit.getCompensatoryInterestRate(),
                credit.getMoratoryInterestRate(),
                credit.getContractSignedAt(),
                credit.getStatus(),
                result);
    }
}
