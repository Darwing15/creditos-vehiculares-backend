package pe.sotomayor.creditos.credit.application.usecase.creditapplication;

import java.util.UUID;

import pe.sotomayor.creditos.credit.application.dto.creditapplication.response.CreditApplicationResolverResponse;

/**
 * Define la consulta del responsable de la resolucion de una solicitud visible.
 *
 * @author DarwinG
 */
public interface GetCreditApplicationResolverUseCase {
    /**
     * Obtiene el responsable de la solicitud en la sucursal autenticada.
     *
     * @param applicationCode codigo publico de la solicitud
     * @return identificador y nombre visible del responsable, si existen
     */
    CreditApplicationResolverResponse getResolver(UUID applicationCode);
}
