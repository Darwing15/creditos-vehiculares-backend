package pe.sotomayor.creditos.reports.application.dto.response;

import java.util.List;

/**
 * Pagina del historial de cobranzas ordenado desde el pago mas reciente.
 *
 * @author DarwinG
 */
public record DashboardPaymentPage(
        List<DashboardPayment> items,
        long totalElements) {
}
