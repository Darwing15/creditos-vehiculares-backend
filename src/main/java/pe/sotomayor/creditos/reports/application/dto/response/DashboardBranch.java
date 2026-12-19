package pe.sotomayor.creditos.reports.application.dto.response;

/**
 * Identificacion minima de una sede para consultar el Dashboard, incluso su historico.
 *
 * @author DarwinG
 */
public record DashboardBranch(
        long id,
        String code,
        String name,
        boolean active) {
}
