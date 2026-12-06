package pe.sotomayor.creditos.reports.application.usecase;

import pe.sotomayor.creditos.reports.application.dto.response.OperationalReportPage;
import pe.sotomayor.creditos.reports.application.model.OperationalReport;

import java.time.LocalDate;

/**
 * Consulta y prepara los datos exportables de los reportes operativos.
 *
 * @author DarwinG
 */
public interface GetOperationalReportUseCase {

    /**
     * Consulta una página y el total que cumple los filtros.
     */
    OperationalReportPage page(OperationalReport report, LocalDate from, LocalDate to, int page, int size);

    /**
     * Consulta el conjunto completo de filas autorizado para exportar.
     */
    OperationalReportPage export(OperationalReport report, LocalDate from, LocalDate to);
}
