package pe.sotomayor.creditos.cash.domain.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import pe.sotomayor.creditos.cash.domain.model.entity.CashTransaction;
import pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals;
import pe.sotomayor.creditos.shared.persistence.BaseRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Consulta el libro de movimientos y sus totales por sesion.
 *
 * @author DarwinG
 */
public interface CashTransactionRepository extends BaseRepository<CashTransaction> {

    Optional<CashTransaction> findBySessionIdAndRequestId(
            long sessionId, UUID requestId);

    @Query(value = """
            SELECT * FROM cash_movements WHERE session_id = :sessionId AND is_deleted = FALSE
            ORDER BY id DESC
            LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<CashTransaction> findRecentBySessionId(
            @Param("sessionId") long sessionId,
            @Param("limit") int limit,
            @Param("offset") long offset);

    @Query("""
            select new pe.sotomayor.creditos.cash.domain.model.valueobject.CashTotals(
                movement.sessionId,
                coalesce(sum(movement.amount) filter (where movement.kind = INCOME), 0BD),
                coalesce(sum(movement.amount) filter (where movement.kind = EXPENSE), 0BD),
                count(movement.id))
            from CashTransaction movement
            where movement.sessionId in :sessionIds
            group by movement.sessionId
            """)
    List<CashTotals> findTotalsBySessionIds(@Param("sessionIds") Collection<Long> sessionIds);

    default CashTotals getTotals(long sessionId) {
        return findTotalsBySessionIds(List.of(sessionId)).stream().findFirst()
                .orElseGet(() -> CashTotals.empty(sessionId));
    }
}
