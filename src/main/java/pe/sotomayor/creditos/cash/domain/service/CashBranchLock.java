package pe.sotomayor.creditos.cash.domain.service;

/**
 * Coordina las escrituras de caja de una misma sucursal.
 *
 * @author DarwinG
 */
public interface CashBranchLock {

    /**
     * Adquiere el bloqueo hasta terminar la transaccion de la operacion de caja.
     * Rechaza sucursales inactivas o eliminadas.
     */
    void lockActiveBranch(long branchId);
}
