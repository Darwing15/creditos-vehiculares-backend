package pe.sotomayor.creditos.reports.application.usecase;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;

/**
 * Consulta el historial de pagos de las sedes autorizadas.
 *
 * @author DarwinG
 */
public interface ListDashboardPaymentsUseCase {
    /**
     * @param page   indice de pagina desde cero
     * @param size   numero maximo de pagos por pagina
     * @param branch sede solicitada, ALL o null para la sesion
     * @return pagos solicitados y total para la paginacion
     */
    DashboardPaymentPage list(int page, int size, String branch);
}
