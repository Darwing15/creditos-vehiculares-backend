package pe.sotomayor.creditos.settings.domain.repository;

import pe.sotomayor.creditos.settings.domain.model.CompanySettings;
import pe.sotomayor.creditos.settings.domain.model.CreditPolicySettings;

/**
 * Almacena los ajustes globales y controla sus versiones de edicion.
 *
 * @author DarwinG
 */
public interface SettingsRepository {
    CompanySettings company();

    CreditPolicySettings policy();

    /**
     * Actualiza la identidad fiscal si la version de la edicion sigue vigente.
     */
    CompanySettings updateCompany(CompanySettings company, long actor);

    /**
     * Actualiza el plazo si la version de la edicion sigue vigente.
     */
    CreditPolicySettings updatePolicy(CreditPolicySettings policy, long actor);
}
