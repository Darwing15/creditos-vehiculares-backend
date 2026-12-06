package pe.sotomayor.creditos.payments.application.mapper;

import org.mapstruct.Mapper;
import pe.sotomayor.creditos.payments.application.dto.response.PaymentResponse;
import pe.sotomayor.creditos.payments.domain.model.entity.Payment;

/**
 * Convierte el pago aplicado en su confirmacion publica.
 *
 * @author DarwinG
 */
@Mapper(componentModel = "spring")
public interface PaymentMapper {

    /**
     * @param payment pago aplicado
     * @return confirmacion de la operacion
     */
    PaymentResponse toResponse(Payment payment);
}
