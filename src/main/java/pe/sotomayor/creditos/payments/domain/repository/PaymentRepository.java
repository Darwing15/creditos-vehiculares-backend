package pe.sotomayor.creditos.payments.domain.repository;

import pe.sotomayor.creditos.payments.domain.model.entity.Payment;
import pe.sotomayor.creditos.shared.persistence.BaseRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Persiste pagos aplicados y recupera el resultado de un reintento.
 *
 * @author DarwinG
 */
public interface PaymentRepository extends BaseRepository<Payment> {

    /**
     * @return pago generado por la solicitud para la cuota indicada.
     */
    Optional<Payment> findByInstallmentIdAndRequestId(long installmentId, UUID requestId);
}
