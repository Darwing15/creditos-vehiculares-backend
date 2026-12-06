package pe.sotomayor.creditos.cash.infrastructure.persistence;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import pe.sotomayor.creditos.cash.domain.service.CashBranchLock;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;

/**
 * Usa la fila de sucursal para serializar aperturas, movimientos y cierres entre instancias.
 *
 * @author DarwinG
 */
@Component
@RequiredArgsConstructor
public class PostgresCashBranchLock implements CashBranchLock {

    private final JdbcClient jdbc;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockActiveBranch(long branchId) {
        var branch = jdbc.sql("""
                        SELECT id FROM branches WHERE id = :branch AND is_active AND NOT is_deleted
                        FOR NO KEY UPDATE
                        """)
                .param("branch", branchId).query(Long.class).optional();
        if (branch.isEmpty()) {
            throw new ConflictException(ErrorCode.BRANCH_INACTIVE, "La sucursal ya no está activa.");
        }
    }
}
