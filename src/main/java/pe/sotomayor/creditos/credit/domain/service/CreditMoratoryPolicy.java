package pe.sotomayor.creditos.credit.domain.service;

import java.math.BigDecimal;

/**
 * Tasa moratoria provisional utilizada durante la formalizacion.
 *
 * @author DarwinG
 */
public final class CreditMoratoryPolicy {
    /**
     * Tasa diaria expresada como porcentaje.
     */
    public static final BigDecimal PROVISIONAL_DAILY_RATE = new BigDecimal("1.00");

    private CreditMoratoryPolicy() {
    }
}
