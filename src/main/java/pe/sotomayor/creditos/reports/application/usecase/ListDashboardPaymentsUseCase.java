package pe.sotomayor.creditos.reports.application.usecase;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;

/**
 * Consulta el historial de pagos de la sucursal autenticada.
 *
 * @author DarwinG
 */
public interface ListDashboardPaymentsUseCase {
    /**
     * @param page indice de pagina desde cero
     * @param size numero maximo de pagos por pagina
     * @return pagos solicitados y total para la paginacion
     */
    DashboardPaymentPage list(int page, int size);
}
