package pe.sotomayor.creditos.reports.application.query;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPayment;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CollectionsOverview;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CreditOverview;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Puerto de lectura de indicadores y cobranzas por sucursal.
 *
 * @author DarwinG
 */
public interface DashboardQuery {
    /**
     * @return cartera vigente y ventas hasta el mes comercial indicado.
     */
    CreditOverview credits(long branchId, LocalDate date, ZoneId zone);

    /**
     * @return mora, ingresos del mes comercial y pagos mas recientes.
     */
    CollectionsOverview collections(long branchId, LocalDate date, ZoneId zone);

    /**
     * @return pagos de la sucursal, ordenados por fecha e identificador descendentes.
     */
    List<DashboardPayment> payments(long branchId, int limit, long offset);

    /**
     * @return numero de pagos que componen el historial de la sucursal.
     */
    long countPayments(long branchId);
}
