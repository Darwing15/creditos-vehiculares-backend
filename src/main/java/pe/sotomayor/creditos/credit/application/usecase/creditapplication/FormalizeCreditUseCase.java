package pe.sotomayor.creditos.credit.application.usecase.creditapplication;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizeCreditRequest;
import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizedCreditResponse;

import java.util.UUID;

/**
 * Permite formalizar y consultar el credito de una solicitud.
 *
 * @author DarwinG
 */
public interface FormalizeCreditUseCase {
    /**
     * Formaliza la solicitud con los datos declarados.
     *
     * @param code    codigo de solicitud aprobada
     * @param request datos de firma y fecha
     * @return credito generado
     */
    FormalizedCreditResponse formalize(UUID code, FormalizeCreditRequest request);

    /**
     * Consulta el credito asociado.
     *
     * @param code codigo de solicitud
     * @return credito visible de la sucursal
     */
    FormalizedCreditResponse get(UUID code);
}
