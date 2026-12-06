package pe.sotomayor.creditos.settings.domain.model;

/**
 * Limite operativo de plazo y version de la fila persistida.
 *
 * @author DarwinG
 */
public record CreditPolicySettings(
        int maxInstallments,
        long version) {
}
