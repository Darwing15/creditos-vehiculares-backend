package pe.sotomayor.creditos.credit.application.service.billing;

import java.math.BigDecimal;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.application.dto.billing.BillingPreviewResponse;
import pe.sotomayor.creditos.credit.application.dto.billing.BillingPreviewResponse.Buyer;
import pe.sotomayor.creditos.credit.application.dto.billing.BillingPreviewResponse.ConfiguredCompany;
import pe.sotomayor.creditos.credit.application.dto.billing.BillingPreviewResponse.VehicleItem;

import pe.sotomayor.creditos.credit.domain.model.entity.Installment;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditStatus;
import pe.sotomayor.creditos.credit.domain.repository.BillingDraftRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.credit.domain.repository.InstallmentRepository;

import pe.sotomayor.creditos.customers.domain.repository.CustomerRepository;

import pe.sotomayor.creditos.settings.domain.repository.SettingsRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;

import pe.sotomayor.creditos.vehicles.domain.repository.VehicleRepository;

/**
 * Consulta los datos del borrador dentro de la sucursal autenticada.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class BillingPreviewService {
    private final CurrentBranchProvider branches;
    private final CreditRepository credits;
    private final InstallmentRepository installments;
    private final CustomerRepository customers;
    private final VehicleRepository vehicles;
    private final SettingsRepository settings;
    private final BillingDraftRepository drafts;

    /**
     * Lee el credito, su cronograma y los datos disponibles en una transaccion de consulta.
     * El estado y el saldo de cuotas se obtienen de la misma instantanea.
     *
     * @param creditCode identificador publico del credito
     * @return datos para preparar el borrador en la sucursal actual
     * @throws ResourceNotFoundException cuando el credito no existe o pertenece a otra sucursal
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public BillingPreviewResponse get(UUID creditCode) {
        Long branch = branches.getCurrentBranchId();
        var credit = credits.findByCreditCodeAndBranchId(creditCode, branch)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CREDIT_NOT_FOUND, "Crédito no encontrado."));

        var schedule = installments.findAllByCreditIdOrderByInstallmentNumberAsc(credit.getId());
        /* Un cronograma incompleto no permite informar el saldo total. */
        BigDecimal remaining = schedule.size() == credit.getInstallmentCount()
                ? schedule.stream().map(Installment::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add)
                : null;
        boolean settled = credit.getStatus() == CreditStatus.PAID_OFF
                && remaining != null && remaining.signum() == 0;

        var buyer = customers.findByIdAndBranchId(credit.getCustomerId(), branch)
                .map(customer -> new Buyer(customer.getFullName(), customer.getDocumentType(),
                        customer.getDocumentNumber()))
                .orElse(null);
        var vehicle = vehicles.findByIdAndBranchId(credit.getVehicleId(), branch)
                .map(unit -> new VehicleItem(String.join(" ", unit.getVehicleType(), unit.getBrand(),
                        unit.getModel()), unit.getChassisNumber()))
                .orElse(null);
        var company = settings.company();

        return new BillingPreviewResponse(
                credit.getCreditNumber(),
                credit.getCurrency(),
                credit.getVehiclePrice(),
                credit.getDownPayment(),
                credit.getFinancedAmount(),
                remaining,
                settled,
                buyer,
                vehicle,
                new ConfiguredCompany(
                        company.legalName(),
                        company.taxId(),
                        company.fiscalAddress()
                ),
                drafts.findLatest(credit.getId()).orElse(null)
        );
    }
}
