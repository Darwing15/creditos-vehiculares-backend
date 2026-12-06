package pe.sotomayor.creditos.credit.application.service.creditapplication;

import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.credit.application.dto.creditapplication.response.CreditApplicationResolverResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationResolverUseCase;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationUseCase;

import pe.sotomayor.creditos.security.domain.repository.UserRepository;

/**
 * Consulta unicamente el nombre actual del responsable de una solicitud accesible.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GetCreditApplicationResolverService implements GetCreditApplicationResolverUseCase {
    private final GetCreditApplicationUseCase applications;
    private final UserRepository users;

    /**
     * {@inheritDoc} La consulta no devuelve correo, rol ni otros datos de la cuenta.
     */
    @Override
    @PreAuthorize("hasAuthority('credit-applications:read')")
    public CreditApplicationResolverResponse getResolver(UUID applicationCode) {

        Long resolvedBy = applications.getByApplicationCode(applicationCode).resolvedBy();

        if (resolvedBy == null)
            return new CreditApplicationResolverResponse(null, null);

        String name = users.findVisibleNameById(resolvedBy)
                .filter(value -> !value.isBlank())
                .orElse(null);

        return new CreditApplicationResolverResponse(resolvedBy, name);
    }
}
