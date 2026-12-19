package pe.sotomayor.creditos.payments.infrastructure.persistence;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionItem;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionPage;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionTotals;
import pe.sotomayor.creditos.payments.application.dto.response.UpcomingPage;
import pe.sotomayor.creditos.payments.application.query.CollectionQuery;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Proyeccion PostgreSQL de cartera, vencimientos e ingresos por moneda.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresCollectionQuery implements CollectionQuery {

    private static final String PENDING = """
            FROM installments i
            JOIN credits c ON c.id = i.credit_id
            JOIN customers k ON k.id = c.customer_id
            WHERE c.branch_id = :branch AND c.status IN ('ACTIVE', 'IN_ARREARS')
              AND NOT c.is_deleted AND NOT i.is_deleted AND NOT k.is_deleted
              AND i.balance > 0
            """;

    private static final String OPEN_INSTALLMENTS = PENDING + " AND i.due_date <= :today ";
    private static final String UPCOMING = PENDING + " AND i.due_date BETWEEN :today AND :through ";

    private static final String FILTERS = """
              AND CAST(:today AS date) - i.due_date BETWEEN :minDays AND :maxDays
              AND (:search = '' OR strpos(lower(k.full_name), lower(:search)) > 0
                                OR strpos(lower(c.credit_number), lower(:search)) > 0)
            """;

    private final JdbcClient jdbc;

    /**
     * {@inheritDoc}
     */
    @Override
    public CollectionPage find(
            long branchId,
            LocalDate date,
            OffsetDateTime startOfDay,
            OffsetDateTime nextDay,
            String search,
            CollectionBand band,
            int page,
            int size) {
        var items = filtered("""
                SELECT c.credit_code, c.credit_number, i.installment_number, k.full_name AS customer_name,
                       k.phone, c.currency, i.due_date, i.balance, CAST(:today AS date) - i.due_date AS days_overdue
                """ + OPEN_INSTALLMENTS + FILTERS + """
                ORDER BY i.due_date, c.id, i.installment_number
                LIMIT :size OFFSET :offset
                """, branchId, date, search, band)
                .param("size", size)
                .param("offset", (long) page * size)
                .query(CollectionItem.class)
                .list();

        long total = filtered("SELECT count(*) " + OPEN_INSTALLMENTS + FILTERS, branchId, date, search, band)
                .query(Long.class).single();
        var totals = jdbc.sql("""
                        SELECT currency, SUM(overdue_balance) AS overdue_balance, SUM(due_today)::bigint AS due_today,
                               SUM(recovered_today) AS recovered_today
                        FROM (
                            SELECT c.currency,
                                   COALESCE(SUM(i.balance) FILTER (WHERE i.due_date < :today), 0) AS overdue_balance,
                                   COUNT(*) FILTER (WHERE i.due_date = :today) AS due_today,
                                   0 AS recovered_today
                        """ + OPEN_INSTALLMENTS + """
                            GROUP BY c.currency
                            UNION ALL
                            SELECT p.currency, 0, 0, SUM(p.amount)
                            FROM payments p
                            JOIN installments i ON i.id = p.installment_id
                            JOIN credits c ON c.id = i.credit_id
                            WHERE c.branch_id = :branch AND p.paid_at >= :startOfDay AND p.paid_at < :nextDay
                            GROUP BY p.currency
                        ) AS figures
                        GROUP BY currency
                        ORDER BY currency
                        """)
                .param("branch", branchId)
                .param("today", date)
                .param("startOfDay", startOfDay)
                .param("nextDay", nextDay)
                .query(CollectionTotals.class)
                .list();
        return new CollectionPage(date, items, total, totals);
    }

    private JdbcClient.StatementSpec filtered(
            String sql,
            long branchId,
            LocalDate date,
            String search,
            CollectionBand band) {
        return jdbc.sql(sql)
                .param("branch", branchId)
                .param("today", date)
                .param("search", search)
                .param("minDays", band.getMinimumDays())
                .param("maxDays", band.getMaximumDays());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UpcomingPage upcoming(
            long branchId,
            LocalDate today,
            LocalDate through,
            int page,
            int size) {
        var window = Map.of("branch", branchId, "today", today, "through", through);
        long total = jdbc.sql("SELECT count(*) " + UPCOMING)
                .params(window).query(Long.class).single();
        long offset = (long) page * size;
        if (size == 0 || offset >= total) {
            return new UpcomingPage(today, List.of(), total);
        }
        var notices = jdbc.sql("""
                        SELECT k.full_name AS customer_name, c.credit_number, i.installment_number,
                               i.due_date, c.currency, i.balance
                        """ + UPCOMING + """
                        ORDER BY i.due_date, c.id, i.installment_number
                        LIMIT :size OFFSET :offset
                        """)
                .params(window)
                .param("size", size)
                .param("offset", offset)
                .query(UpcomingPage.Notice.class)
                .list();
        return new UpcomingPage(today, notices, total);
    }
}
