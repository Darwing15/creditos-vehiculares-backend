package pe.sotomayor.creditos.credit.application.service.billing;

import java.util.Objects;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.application.dto.billing.SaveBillingDraftRequest;
import pe.sotomayor.creditos.credit.domain.model.entity.Credit;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.BuyerDocumentType;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.Type;
import pe.sotomayor.creditos.credit.domain.repository.BillingDraftRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;

import pe.sotomayor.creditos.customers.domain.repository.CustomerRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

/**
 * Guarda el borrador fiscal dentro del credito visible y conserva el historial de cambios.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class BillingDraftService {
    private final CreditRepository credits;
    private final CustomerRepository customers;
    private final BillingDraftRepository drafts;
    private final CurrentBranchProvider branches;
    private final CurrentUserProvider users;

    /**
     * Verifica la version consultada y agrega una revision auditada.
     *
     * @param creditCode identificador publico del credito
     * @param request datos revisados y version de partida
     * @return datos de la nueva revision
     * @throws ResourceNotFoundException si el credito no es visible en la sucursal
     * @throws ConflictException si la revision de partida quedo obsoleta
     * @throws ValidationException si faltan datos del comprador del tipo seleccionado
     */
    @Transactional
    public BillingDraft save(UUID creditCode, SaveBillingDraftRequest request) {
        var branch = branches.getCurrentBranchId();
        var credit = credits.findByCreditCodeAndBranchId(creditCode, branch)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CREDIT_NOT_FOUND, "Crédito no encontrado."));

        Integer currentVersion = drafts.findLatest(credit.getId()).map(BillingDraft::version).orElse(null);
        if (!Objects.equals(currentVersion, request.expectedVersion()))
            throw staleDraft();

        int nextVersion = currentVersion == null ? 1 : currentVersion + 1;
        var draft = switch (request.type()) {
            case FACTURA -> invoice(request, nextVersion);
            case BOLETA -> receipt(credit, request, nextVersion);
        };

        if (!drafts.append(credit.getId(), draft, users.getCurrentUserId()))
            throw staleDraft();

        return draft;
    }

    private static BillingDraft invoice(SaveBillingDraftRequest request, int version) {
        String name = request.buyerName() == null ? "" : request.buyerName().strip();
        if (request.buyerRuc() == null || name.isEmpty() || name.codePoints().anyMatch(Character::isISOControl))
            throw new ValidationException(ErrorCode.VALIDATION_ERROR, "Ingresa el RUC y la razón social para la factura.");

        return new BillingDraft(Type.FACTURA, BuyerDocumentType.RUC, request.buyerRuc(), name, version);
    }

    private BillingDraft receipt(Credit credit, SaveBillingDraftRequest request, int version) {
        if (request.buyerRuc() != null || request.buyerName() != null)
            throw new ValidationException(ErrorCode.VALIDATION_ERROR, "La boleta usa los datos del cliente del crédito.");

        var customer = customers.findByIdAndBranchId(credit.getCustomerId(), credit.getBranchId())
                .orElseThrow(() -> new ValidationException(ErrorCode.VALIDATION_ERROR,
                        "Se requiere un cliente visible para preparar la boleta."));

        return new BillingDraft(Type.BOLETA, BuyerDocumentType.valueOf(customer.getDocumentType().name()),
                customer.getDocumentNumber(), customer.getFullName(), version);
    }

    private static ConflictException staleDraft() {
        return new ConflictException(ErrorCode.CONCURRENT_MODIFICATION, "Recarga el borrador antes de guardarlo.");
    }
}
