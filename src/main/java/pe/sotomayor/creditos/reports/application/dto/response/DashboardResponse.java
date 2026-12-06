package pe.sotomayor.creditos.reports.application.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resumen de la sucursal en su fecha comercial. Cada bloque es nulo cuando
 * el usuario carece del permiso de lectura correspondiente.
 *
 * @author DarwinG
 */
public record DashboardResponse(
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate date,
        CreditOverview credit,
        CollectionsOverview collections
) {

    /**
     * Indicadores de creditos formalizados y serie cronologica de seis meses.
     *
     * @author DarwinG
     */
    public record CreditOverview(long activeCredits, long totalSales, List<MonthlySales> monthlySales) {
    }

    /**
     * Precios contractuales de los vehiculos vendidos en el mes, por moneda.
     *
     * @author DarwinG
     */
    public record MonthlySales(
            @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate month,
            BigDecimal pen,
            BigDecimal usd
    ) {
    }

    /**
     * Cuotas vencidas con saldo, pagos del mes por moneda y pagos recientes.
     *
     * @author DarwinG
     */
    public record CollectionsOverview(
            long overdueInstallments,
            List<CurrencyAmount> monthlyIncome,
            List<DashboardPayment> recentPayments
    ) {
    }

    /**
     * Total en la moneda original de los pagos.
     *
     * @author DarwinG
     */
    public record CurrencyAmount(FinancingCurrency currency, BigDecimal amount) {
    }
}
