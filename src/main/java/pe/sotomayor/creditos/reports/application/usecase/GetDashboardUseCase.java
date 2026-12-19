package pe.sotomayor.creditos.reports.application.usecase;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardBranch;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;

import java.util.List;

/**
 * Consulta sedes y bloques autorizados del Dashboard.
 *
 * @author DarwinG
 */
public interface GetDashboardUseCase {
    /**
     * @param canReadCredit      autoridad de lectura de creditos, resuelta en el servidor
     * @param canReadCollections autoridad de lectura de pagos, resuelta en el servidor
     * @param branch             sede solicitada, ALL o null para la sesion
     * @return resumen comercial de las sedes autorizadas
     */
    DashboardResponse get(boolean canReadCredit, boolean canReadCollections, String branch);

    /**
     * Devuelve las sedes visibles en el selector del Dashboard.
     */
    List<DashboardBranch> branches();
}
