package pe.sotomayor.creditos.reports.application.usecase;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;

/**
 * Consulta los bloques autorizados del dashboard.
 *
 * @author DarwinG
 */
public interface GetDashboardUseCase {
    /**
     * @param canReadCredit      autoridad de lectura de creditos, resuelta en el servidor
     * @param canReadCollections autoridad de lectura de pagos, resuelta en el servidor
     * @return resumen comercial de la sucursal autenticada
     */
    DashboardResponse get(boolean canReadCredit, boolean canReadCollections);
}
