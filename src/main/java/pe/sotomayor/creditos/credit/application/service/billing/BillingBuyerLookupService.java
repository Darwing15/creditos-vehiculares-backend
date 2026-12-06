package pe.sotomayor.creditos.credit.application.service.billing;

import java.time.Clock;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import pe.sotomayor.creditos.credit.application.dto.billing.BillingBuyerLookupResponse;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.customers.domain.exception.IdentityLookupException;
import pe.sotomayor.creditos.customers.domain.service.IdentityLookupBudget;
import pe.sotomayor.creditos.customers.domain.service.IdentityLookupPolicy;
import pe.sotomayor.creditos.customers.domain.service.IdentityLookupProvider;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

/**
 * Consulta un RUC para un credito visible y aplica el presupuesto compartido de Factiliza.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class BillingBuyerLookupService {
    private final CreditRepository credits;
    private final CurrentBranchProvider branches;
    private final CurrentUserProvider users;
    private final IdentityLookupPolicy policy;
    private final IdentityLookupBudget budget;
    private final IdentityLookupProvider provider;
    private final Clock clock;

    /**
     * Verifica el alcance del credito antes de reservar un intento externo.
     * La consulta se realiza sin guardar datos en el cliente ni en el borrador.
     *
     * @param creditCode identificador publico del credito
     * @param ruc numero previamente validado de once digitos
     * @return RUC consultado y nombre o razon social devueltos por el proveedor
     * @throws ResourceNotFoundException cuando el credito no es visible en la sucursal
     * @throws IdentityLookupException cuando la consulta esta deshabilitada o falla
     */
    public BillingBuyerLookupResponse lookup(UUID creditCode, String ruc) {
        if (credits.findByCreditCodeAndBranchId(creditCode, branches.getCurrentBranchId()).isEmpty())
            throw new ResourceNotFoundException(ErrorCode.CREDIT_NOT_FOUND, "Crédito no encontrado.");
        if (!policy.enabled())
            throw IdentityLookupException.disabled();

        budget.reserve(users.getCurrentUserId(), clock.instant());
        return new BillingBuyerLookupResponse(ruc, provider.lookupRuc(ruc));
    }
}
