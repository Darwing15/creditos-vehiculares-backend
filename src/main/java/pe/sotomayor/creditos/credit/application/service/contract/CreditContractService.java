package pe.sotomayor.creditos.credit.application.service.contract;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import pe.sotomayor.creditos.credit.application.dto.contract.ContractPreparationResponse;
import pe.sotomayor.creditos.credit.application.dto.contract.PrepareContractsRequest;
import pe.sotomayor.creditos.credit.application.mapper.contract.ContractIssueMapper;
import pe.sotomayor.creditos.credit.application.port.contract.SignedContractPdf;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.CreditContractUseCase;

import pe.sotomayor.creditos.credit.domain.model.entity.CreditApplication;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.credit.domain.model.valueobject.ContractIssue;
import pe.sotomayor.creditos.credit.domain.repository.ContractIssueRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditApplicationRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.credit.domain.service.installment.BusinessDayCalendar;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentDueDateGenerator;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentScheduleGenerator;

import pe.sotomayor.creditos.customers.domain.model.entity.Customer;
import pe.sotomayor.creditos.customers.domain.model.enumeration.CustomerDocumentType;
import pe.sotomayor.creditos.customers.domain.repository.CustomerRepository;

import pe.sotomayor.creditos.settings.application.port.ContractTemplatePdf;
import pe.sotomayor.creditos.settings.domain.model.ActiveContractTemplate;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateType;
import pe.sotomayor.creditos.settings.domain.repository.ContractTemplateRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import pe.sotomayor.creditos.vehicles.domain.model.entity.Vehicle;
import pe.sotomayor.creditos.vehicles.domain.model.enumeration.VehicleStatus;
import pe.sotomayor.creditos.vehicles.domain.repository.VehicleRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Prepara y archiva los contratos de una solicitud dentro de la sucursal autorizada.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class CreditContractService implements CreditContractUseCase {
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final CreditApplicationRepository applications;
    private final CreditRepository credits;
    private final CustomerRepository customers;
    private final VehicleRepository vehicles;
    private final ContractTemplateRepository templates;
    private final ContractIssueRepository issues;
    private final ContractTemplatePdf renderer;
    private final SignedContractPdf signedPdf;
    private final InstallmentDueDateGenerator dates;
    private final InstallmentScheduleGenerator schedules;
    private final BusinessDayCalendar calendar;
    private final CurrentBranchProvider branch;
    private final CurrentUserProvider user;
    private final ContractIssueMapper mapper;
    private final Clock clock;

    @Override
    public ContractPreparationResponse get(UUID applicationCode) {
        var application = application(applicationCode);
        var customer = customer(application);
        var vehicle = vehicle(application);
        var blockers = blockers(application, customer, vehicle, templates.findActive());
        return new ContractPreparationResponse(
                application.getApplicationNumber(),
                customer.getFullName(),
                customer.getDocumentNumber(),
                String.join(" ", vehicle.getVehicleType(), vehicle.getBrand(), vehicle.getModel()),
                application.getCurrency().name(),
                application.getVehiclePrice(),
                application.getDownPayment(),
                application.getFinancedAmount(),
                application.getCompensatoryInterestRate(),
                application.getInstallmentCount(),
                blockers, ContractInputFields.defaults(customer),
                issues.list(application.getId()).stream().map(mapper::toResponse).toList());
    }

    @Override
    public ContractPreparationResponse.Issue issue(UUID applicationCode, PrepareContractsRequest request) {
        var application = application(applicationCode);
        UUID currentCode = issues.findLatestCode(application.getId()).orElse(null);
        if (!Objects.equals(currentCode, request.expectedIssueCode())) {
            throw new ConflictException(ErrorCode.CONCURRENT_MODIFICATION, "The current contract issue changed");
        }
        var customer = customer(application);
        var vehicle = vehicle(application);
        var activeTemplates = templates.findActive();
        if (!blockers(application, customer, vehicle, activeTemplates).isEmpty()) {
            throw new ConflictException(ErrorCode.CREDIT_CONTRACT_UNAVAILABLE,
                    "Contract preparation prerequisites are not satisfied");
        }
        validateDates(application, request);
        int count = application.getInstallmentCount();
        var dueDates = dates.generate(request.firstDueDate(), count, Set.of());
        var schedule = schedules.plan(application.getFinancedAmount(), count,
                application.getCompensatoryInterestRate(), dueDates);
        var snapshot = ContractIssueValues.from(application, customer, vehicle, request, schedule);
        long actor = user.getCurrentUserId();
        UUID issueCode = UUID.randomUUID();
        String reference = "Expediente " + application.getApplicationNumber() + " | " + issueCode;

        var files = activeTemplates.stream().map(template -> {
            var values = template.type() == ContractTemplateType.DEBT_RECOGNITION ?
                    snapshot.debt() : snapshot.assignment();
            var result = renderer.render(template.docx(), values, reference);
            return new ContractIssue.IssuedFile(template.type(), template.version(), result.pages(), result.pdf());
        }).toList();

        return mapper.toResponse(issues.save(
                application.getId(),
                request.expectedIssueCode(),
                issueCode,
                request.debtDate(),
                request.assignmentDate(),
                request.firstDueDate(),
                actor,
                snapshot,
                files)
        );
    }

    @Override
    public ContractPreparationResponse.Issue archive(UUID applicationCode,
                                                     UUID issueCode,
                                                     ContractTemplateType type,
                                                     LocalDate signedOn,
                                                     boolean confirmed,
                                                     byte[] pdf) {

        var application = application(applicationCode);

        var issue = issues.find(application.getId(), issueCode).orElseThrow(CreditContractService::notFound);

        var expected = type == ContractTemplateType.DEBT_RECOGNITION ? issue.debtDate() : issue.assignmentDate();

        if (!confirmed
                || !expected.equals(signedOn)
                || signedOn.isAfter(LocalDate.now(clock.withZone(LIMA)))
                || pdf.length == 0 || pdf.length > MAX_PDF_BYTES) {
            throw new ValidationException(ErrorCode.CREDIT_CONTRACT_SIGNATURE_INVALID,
                    "Confirm the copy and use the printed date, a valid PDF and a date no later than today");
        }
        int pages = issue.documents().stream().filter(doc -> doc.type() == type).findFirst()
                .orElseThrow(CreditContractService::notFound).pages();
        if (signedPdf.inspect(pdf) < pages) {
            throw new ValidationException(ErrorCode.CREDIT_CONTRACT_PDF_INVALID,
                    "The signed copy has fewer pages than the issued document");
        }
        return mapper.toResponse(issues.archive(application.getId(), issueCode, type,
                new ContractIssue.SignedFile(signedOn, user.getCurrentUserId(), pdf)));
    }

    @Override
    public byte[] download(UUID applicationCode, UUID issueCode, ContractTemplateType type, boolean signed) {
        var application = application(applicationCode);
        return issues.findFile(application.getId(), issueCode, type, signed)
                .orElseThrow(CreditContractService::notFound);
    }

    private CreditApplication application(UUID code) {
        return applications.findByApplicationCodeAndBranchId(code, branch.getCurrentBranchId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CREDIT_APPLICATION_NOT_FOUND,
                        "Credit application was not found"));
    }

    private Customer customer(CreditApplication application) {
        return customers.findById(application.getCustomerId())
                .filter(item -> application.getBranchId().equals(item.getBranchId()))
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CUSTOMER_NOT_FOUND, "Customer was not found"));
    }

    private Vehicle vehicle(CreditApplication application) {
        return vehicles.findById(application.getVehicleId())
                .filter(item -> application.getBranchId().equals(item.getBranchId()))
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.VEHICLE_NOT_FOUND, "Vehicle was not found"));
    }

    private List<String> blockers(CreditApplication application, Customer customer, Vehicle vehicle,
                                  List<ActiveContractTemplate> activeTemplates) {
        var blockers = new ArrayList<String>();
        if (application.getStatus() != CreditApplicationStatus.APPROVED) {
            blockers.add("La solicitud debe estar aprobada.");
        }
        if (credits.existsIncludingDeleted(application.getId())) {
            blockers.add("La solicitud ya tiene un crédito. Puedes consultar sus contratos archivados.");
        } else if (vehicle.getStatus() != VehicleStatus.RESERVED) {
            blockers.add("La unidad debe estar reservada.");
        }
        if (!Boolean.TRUE.equals(customer.getActive())) {
            blockers.add("El cliente debe estar activo para emitir contratos.");
        }
        if (application.getCurrency() != FinancingCurrency.PEN || customer.getDocumentType() != CustomerDocumentType.DNI) {
            blockers.add("Las plantillas vigentes se emiten para operaciones en soles y clientes con DNI.");
        }
        if (activeTemplates.size() != ContractTemplateType.values().length) {
            blockers.add("Activa una plantilla para cada contrato en Configuración.");
        }
        return List.copyOf(blockers);
    }

    private void validateDates(CreditApplication application, PrepareContractsRequest request) {
        var approval = application.getResolvedAt().atZoneSameInstant(LIMA).toLocalDate();
        if (request.debtDate().isBefore(approval) || request.assignmentDate().isBefore(request.debtDate())
                || !request.firstDueDate().isAfter(request.debtDate())
                || !calendar.isBusinessDay(request.firstDueDate(), Set.of())) {
            throw new ValidationException(ErrorCode.CREDIT_CONTRACT_DATES_INVALID,
                    "Invalid contract dates or first installment date");
        }
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(ErrorCode.RESOURCE_NOT_FOUND, "Contract document was not found");
    }
}
