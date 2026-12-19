package pe.sotomayor.creditos.reports.application.query;

import pe.sotomayor.creditos.reports.application.model.OperationalReport;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Puerto de lectura para las proyecciones operativas de una sucursal.
 *
 * @author DarwinG
 */
public interface OperationalReportQuery {

    /**
     * Cuenta las filas que cumplen los filtros.
     */
    long count(OperationalReport report, Filter filter);

    /**
     * Recupera las filas ordenadas con el límite solicitado.
     */
    List<List<Object>> list(OperationalReport report, Filter filter, int limit, long offset);

    /**
     * Filtro autorizado con instantes de inicio inclusivo y fin exclusivo en hora de Lima.
     *
     * @author DarwinG
     */
    record Filter(
            long branchId,
            OffsetDateTime start,
            OffsetDateTime endExclusive,
            LocalDate cutoff) {
    }
}
