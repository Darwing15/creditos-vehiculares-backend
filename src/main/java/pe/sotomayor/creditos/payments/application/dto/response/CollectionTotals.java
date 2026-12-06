package pe.sotomayor.creditos.payments.application.dto.response;

import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import java.math.BigDecimal;

/**
 * Indicadores de cobranza de la sucursal para una moneda.
 *
 * @author DarwinG
 */
public record CollectionTotals(
        FinancingCurrency currency,
        BigDecimal overdueBalance,
        long dueToday,
        BigDecimal recoveredToday) {
}
