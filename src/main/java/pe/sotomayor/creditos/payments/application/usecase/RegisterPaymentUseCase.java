package pe.sotomayor.creditos.payments.application.usecase;

import pe.sotomayor.creditos.payments.application.dto.request.RegisterPaymentRequest;
import pe.sotomayor.creditos.payments.application.dto.response.PaymentResponse;

import java.util.UUID;

/**
 * Registra y aplica un pago en una cuota exigible de la sucursal.
 *
 * @author DarwinG
 */
public interface RegisterPaymentUseCase {

    /**
     * @param creditCode        codigo publico del credito
     * @param installmentNumber numero de cuota en el cronograma
     * @param request           datos del pago y clave de reintento
     * @return confirmacion del pago aplicado
     */
    PaymentResponse register(UUID creditCode, int installmentNumber, RegisterPaymentRequest request);
}
