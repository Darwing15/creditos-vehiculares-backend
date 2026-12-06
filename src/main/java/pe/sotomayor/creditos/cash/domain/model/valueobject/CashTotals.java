package pe.sotomayor.creditos.cash.domain.model.valueobject;

import java.math.BigDecimal;

/**
 * Totales de los movimientos registrados en una sesion de caja.
 *
 * @author DarwinG
 */
public record CashTotals(
        long sessionId,
        BigDecimal income,
        BigDecimal expense,
        long movementCount) {

    public static CashTotals empty(long sessionId) {
        return new CashTotals(
                sessionId,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                0
        );
    }
}
