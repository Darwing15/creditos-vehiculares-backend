package pe.sotomayor.creditos.credit.domain.repository;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import pe.sotomayor.creditos.credit.domain.model.entity.Credit;
import pe.sotomayor.creditos.shared.persistence.BaseRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Define el contrato de persistencia para la entidad {@link Credit}.
 *
 * <p>
 * Mantiene desacoplado el dominio de la implementacion concreta
 * de persistencia.
 * </p>
 *
 * @author DarwinG
 */
public interface CreditRepository extends BaseRepository<Credit> {
    /**
     * Consulta el credito visible de una solicitud de la sucursal.
     *
     * @param creditApplicationId identificador interno de la solicitud
     * @param branchId            sucursal del contexto autenticado
     * @return credito visible si existe
     */
    Optional<Credit> findByCreditApplicationIdAndBranchId(Long creditApplicationId, Long branchId);

    /**
     * Consulta el credito de la sucursal por su identificador publico.
     *
     * @param code     identificador publico del credito
     * @param branchId identificador de la sucursal
     * @return credito visible en la sucursal, si existe
     */
    Optional<Credit> findByCreditCodeAndBranchId(UUID code, Long branchId);

    /**
     * Obtiene el credito de la sucursal y serializa los pagos de sus cuotas.
     *
     * @param code     codigo publico del credito
     * @param branchId sucursal autenticada
     * @return credito bloqueado hasta el fin de la transaccion
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Credit c where c.creditCode = :code and c.branchId = :branchId")
    Optional<Credit> findForPayment(@Param("code") UUID code, @Param("branchId") long branchId);

    /**
     * Incluye creditos eliminados logicamente al comprobar la unicidad historica.
     *
     * @param applicationId identificador interno de la solicitud
     * @return verdadero si existe cualquier credito asociado
     */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM credits WHERE credit_application_id = :applicationId)", nativeQuery = true)
    boolean existsIncludingDeleted(@Param("applicationId") Long applicationId);
}
