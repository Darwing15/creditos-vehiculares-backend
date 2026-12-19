package pe.sotomayor.creditos.reports.application.query;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardBranch;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardPayment;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CollectionsOverview;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CreditOverview;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Puerto de lectura de indicadores y cobranzas para las sedes autorizadas de una consulta.
 *
 * @author DarwinG
 */
public interface DashboardQuery {
    /**
     * Devuelve solo los datos de seleccion de sedes no eliminadas.
     */
    List<DashboardBranch> branches();

    /**
     * @param branchIds sedes autorizadas para la lectura
     * @return cartera vigente y ventas hasta el mes comercial indicado.
     */
    CreditOverview credits(List<Long> branchIds, LocalDate date, ZoneId zone);

    /**
     * @param branchIds sedes autorizadas para la lectura
     * @return mora, ingresos del mes comercial y pagos mas recientes.
     */
    CollectionsOverview collections(List<Long> branchIds, LocalDate date, ZoneId zone);

    /**
     * @param branchIds sedes autorizadas para la lectura
     * @return pagos de las sedes seleccionadas, ordenados por fecha e identificador descendentes.
     */
    List<DashboardPayment> payments(List<Long> branchIds, int limit, long offset);

    /**
     * @param branchIds sedes autorizadas para la lectura
     * @return numero de pagos que componen el historial de las sedes seleccionadas.
     */
    long countPayments(List<Long> branchIds);
}
