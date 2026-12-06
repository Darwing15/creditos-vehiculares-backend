package pe.sotomayor.creditos.reports.infrastructure.persistence;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import pe.sotomayor.creditos.reports.application.model.OperationalReport;
import pe.sotomayor.creditos.reports.application.query.OperationalReportQuery;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Proyecta créditos, mora y solicitudes con el alcance de sucursal aplicado en SQL.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresOperationalReportQuery implements OperationalReportQuery {

    private static final String PLACEMENTS = """
            SELECT (c.contract_signed_at AT TIME ZONE 'America/Lima')::date AS signed_on,
                   b.name, c.credit_number, COALESCE(k.full_name, 'Cliente retirado'),
                   COALESCE(NULLIF(concat_ws(' ', v.brand, v.model), ''), 'Vehículo retirado'),
                   c.currency, c.financed_amount,
                   COALESCE((SELECT SUM(i.compensatory_interest_amount) FROM installments i
                             WHERE i.credit_id = c.id AND NOT i.is_deleted), 0) AS projected_interest,
                   c.id, c.contract_signed_at
            FROM credits c
            JOIN branches b ON b.id = c.branch_id
            LEFT JOIN customers k ON k.id = c.customer_id AND NOT k.is_deleted
            LEFT JOIN vehicles v ON v.id = c.vehicle_id AND NOT v.is_deleted
            WHERE c.branch_id = :branch AND NOT c.is_deleted
              AND c.contract_signed_at >= :start AND c.contract_signed_at < :endExclusive
            """;

    private static final String ARREARS = """
            WITH overdue AS (
                SELECT c.id AS credit_id, b.name AS branch, c.credit_number, k.full_name AS customer,
                       c.currency, CAST(:cutoff AS date) - i.due_date AS days_overdue,
                       i.balance + COALESCE((
                           SELECT SUM(p.amount) FROM payments p
                           WHERE p.installment_id = i.id AND p.paid_at >= :endExclusive
                       ), 0) AS balance
                FROM installments i
                JOIN credits c ON c.id = i.credit_id
                JOIN branches b ON b.id = c.branch_id
                JOIN customers k ON k.id = c.customer_id
                WHERE c.branch_id = :branch AND NOT c.is_deleted AND NOT i.is_deleted AND NOT k.is_deleted
                  AND c.contract_signed_at < :endExclusive AND i.due_date < :cutoff
            ), bands AS (
                SELECT *, CASE
                    WHEN days_overdue <= 30 THEN '1-30'
                    WHEN days_overdue <= 60 THEN '31-60'
                    WHEN days_overdue <= 90 THEN '61-90'
                    ELSE '91+'
                END AS band
                FROM overdue
                WHERE balance > 0
            )
            SELECT branch, credit_number, customer, band, COUNT(*) AS installments,
                   MAX(days_overdue) AS max_days, currency, SUM(balance) AS overdue_balance, credit_id
            FROM bands
            GROUP BY credit_id, branch, credit_number, customer, currency, band
            """;

    private static final String ADVISORS = """
            SELECT b.name, COALESCE(u.full_name, 'Sin asesor registrado') AS advisor,
                   COUNT(*) AS submitted,
                   COUNT(*) FILTER (WHERE ca.status = 'APPROVED' AND ca.resolved_at < :endExclusive) AS approved,
                   ROUND(100.0 * COUNT(*) FILTER (
                       WHERE ca.status = 'APPROVED' AND ca.resolved_at < :endExclusive
                   ) / COUNT(*), 2) AS approval_rate,
                   u.id AS advisor_id
            FROM credit_applications ca
            JOIN branches b ON b.id = ca.branch_id
            LEFT JOIN users u ON u.id = ca.created_by AND NOT u.is_deleted
            WHERE ca.branch_id = :branch AND NOT ca.is_deleted
              AND ca.created_at >= :start AND ca.created_at < :endExclusive
            GROUP BY b.name, u.id, u.full_name
            """;

    private final JdbcClient jdbc;

    @Override
    public long count(OperationalReport report, Filter filter) {
        return statement("SELECT COUNT(*) FROM (" + projection(report) + ") report_rows", report, filter)
                .query(Long.class).single();
    }

    @Override
    public List<List<Object>> list(OperationalReport report, Filter filter, int limit, long offset) {
        String order = switch (report) {
            case PLACEMENTS -> "contract_signed_at DESC, id DESC";
            case ARREARS -> "max_days DESC, credit_id DESC, band";
            case ADVISORS -> "approval_rate DESC, submitted DESC, advisor, advisor_id NULLS LAST";
        };
        return statement(projection(report) + " ORDER BY " + order + " LIMIT :limit OFFSET :offset", report, filter)
                .param("limit", limit)
                .param("offset", offset)
                .query((rs, rowNumber) -> {
                    var values = new ArrayList<>(report.columns().size());
                    for (var column : report.columns()) {
                        int index = values.size() + 1;
                        Object value = switch (column.type()) {
                            case DATE -> rs.getObject(index, LocalDate.class).toString();
                            case TEXT -> rs.getString(index);
                            case MONEY, PERCENT -> rs.getBigDecimal(index);
                            case INTEGER -> rs.getLong(index);
                        };
                        values.add(value);
                    }
                    return List.copyOf(values);
                }).list();
    }

    private String projection(OperationalReport report) {
        return switch (report) {
            case PLACEMENTS -> PLACEMENTS;
            case ARREARS -> ARREARS;
            case ADVISORS -> ADVISORS;
        };
    }

    private JdbcClient.StatementSpec statement(String sql, OperationalReport report, Filter filter) {
        var statement = jdbc.sql(sql)
                .param("branch", filter.branchId())
                .param("endExclusive", filter.endExclusive());
        return report == OperationalReport.ARREARS
                ? statement.param("cutoff", filter.cutoff())
                : statement.param("start", filter.start());
    }
}
