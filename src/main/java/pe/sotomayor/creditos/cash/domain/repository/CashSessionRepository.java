package pe.sotomayor.creditos.cash.domain.repository;

import pe.sotomayor.creditos.cash.domain.model.entity.CashSession;
import pe.sotomayor.creditos.shared.persistence.BaseRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Acceso a sesiones de caja en el ambito de la sucursal.
 *
 * @author DarwinG
 */
public interface CashSessionRepository extends BaseRepository<CashSession> {

    List<CashSession> findTop20ByBranchIdOrderByIdDesc(long branchId);

    Optional<CashSession> findByIdAndBranchId(long id, long branchId);

    Optional<CashSession> findByBranchIdAndOpeningRequestId(long branchId, UUID requestId);

    boolean existsByIdAndBranchId(long id, long branchId);

    boolean existsByBranchIdAndClosedAtIsNull(long branchId);

    /** @return sesión abierta en la sucursal indicada, si existe. */
    Optional<CashSession> findByBranchIdAndClosedAtIsNull(long branchId);
}
