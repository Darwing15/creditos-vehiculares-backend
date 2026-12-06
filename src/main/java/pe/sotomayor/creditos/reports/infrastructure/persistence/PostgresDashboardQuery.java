package pe.sotomayor.creditos.reports.infrastructure.persistence;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPayment;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CollectionsOverview;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CreditOverview;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CurrencyAmount;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.MonthlySales;

import pe.sotomayor.creditos.reports.application.query.DashboardQuery;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Proyecta las tablas de creditos y pagos sin cargar entidades ni modificar saldos.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresDashboardQuery implements DashboardQuery {

    private static final String BRANCH_PAYMENTS = """
            FROM payments p
            JOIN installments i ON i.id = p.installment_id
            JOIN credits c ON c.id = i.credit_id
            """;

    private final JdbcClient jdbc;

    @Override
    public CreditOverview credits(long branchId, LocalDate date, ZoneId zone) {
        var counts = jdbc.sql("""
                        SELECT COUNT(*) FILTER (WHERE status IN ('ACTIVE', 'IN_ARREARS')) AS active_credits,
                               COUNT(*) AS total_sales
                        FROM credits
                        WHERE branch_id = :branch AND NOT is_deleted
                        """)
                .param("branch", branchId)
                .query((rs, rowNum) -> new CreditCounts(rs.getLong("active_credits"), rs.getLong("total_sales")))
                .single();

        var currentMonth = date.withDayOfMonth(1);
        var firstMonth = currentMonth.minusMonths(5);
        var sales = jdbc.sql("""
                        WITH sales AS (
                            SELECT date_trunc('month', contract_signed_at AT TIME ZONE :zone)::date AS month,
                                   SUM(vehicle_price) FILTER (WHERE currency = 'PEN') AS pen,
                                   SUM(vehicle_price) FILTER (WHERE currency = 'USD') AS usd
                            FROM credits
                            WHERE branch_id = :branch AND NOT is_deleted
                              AND contract_signed_at >= :firstInstant AND contract_signed_at < :nextInstant
                            GROUP BY 1
                        )
                        SELECT calendar.month::date AS month, COALESCE(sales.pen, 0) AS pen,
                               COALESCE(sales.usd, 0) AS usd
                        FROM generate_series(CAST(:firstMonth AS timestamp), CAST(:currentMonth AS timestamp),
                                             INTERVAL '1 month') AS calendar(month)
                        LEFT JOIN sales ON sales.month = calendar.month::date
                        ORDER BY calendar.month
                        """)
                .param("branch", branchId)
                .param("zone", zone.getId())
                .param("firstInstant", firstMonth.atStartOfDay(zone).toOffsetDateTime())
                .param("nextInstant", currentMonth.plusMonths(1).atStartOfDay(zone).toOffsetDateTime())
                .param("firstMonth", firstMonth)
                .param("currentMonth", currentMonth)
                .query(MonthlySales.class).list();
        return new CreditOverview(counts.activeCredits(), counts.totalSales(), sales);
    }

    @Override
    public CollectionsOverview collections(long branchId, LocalDate date, ZoneId zone) {
        long overdue = jdbc.sql("""
                        SELECT COUNT(*)
                        FROM installments i
                        JOIN credits c ON c.id = i.credit_id
                        JOIN customers k ON k.id = c.customer_id
                        WHERE c.branch_id = :branch AND c.status IN ('ACTIVE', 'IN_ARREARS')
                          AND NOT c.is_deleted AND NOT i.is_deleted AND NOT k.is_deleted
                          AND i.balance > 0 AND i.due_date < :today
                        """)
                .param("branch", branchId)
                .param("today", date)
                .query(Long.class).single();

        var currentMonth = date.withDayOfMonth(1);
        var income = jdbc.sql("SELECT p.currency, SUM(p.amount) AS amount " + BRANCH_PAYMENTS + """
                        WHERE c.branch_id = :branch AND p.paid_at >= :monthStart AND p.paid_at < :nextMonth
                        GROUP BY p.currency
                        ORDER BY p.currency
                        """)
                .param("branch", branchId)
                .param("monthStart", currentMonth.atStartOfDay(zone).toOffsetDateTime())
                .param("nextMonth", currentMonth.plusMonths(1).atStartOfDay(zone).toOffsetDateTime())
                .query(CurrencyAmount.class).list();

        return new CollectionsOverview(overdue, income, payments(branchId, 3, 0));
    }

    @Override
    public List<DashboardPayment> payments(long branchId, int limit, long offset) {
        return jdbc.sql("""
                        SELECT p.code, k.full_name AS customer_name, c.credit_number, i.installment_number,
                               p.currency, p.amount, p.method, p.paid_at
                        """ + BRANCH_PAYMENTS + """
                        LEFT JOIN customers k ON k.id = c.customer_id AND NOT k.is_deleted
                        WHERE c.branch_id = :branch
                        ORDER BY p.paid_at DESC, p.id DESC
                        LIMIT :limit OFFSET :offset
                        """)
                .param("branch", branchId)
                .param("limit", limit)
                .param("offset", offset)
                .query(DashboardPayment.class).list();
    }

    @Override
    public long countPayments(long branchId) {
        return jdbc.sql("SELECT COUNT(*) " + BRANCH_PAYMENTS + "WHERE c.branch_id = :branch")
                .param("branch", branchId)
                .query(Long.class).single();
    }

    /**
     * Cantidades acumuladas de creditos formalizados por estado.
     */
    private record CreditCounts(long activeCredits, long totalSales) {
    }
}
