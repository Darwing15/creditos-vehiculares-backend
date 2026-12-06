package pe.sotomayor.creditos.settings.application.usecase;

import pe.sotomayor.creditos.settings.application.dto.SettingsValues.Company;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.CreditLimits;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.CreditPolicy;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.Integrations;

/**
 * Consulta y edita la configuracion global por seccion.
 *
 * @author DarwinG
 */
public interface SystemSettingsUseCase {
    Company company();

    Company updateCompany(Company company);

    CreditPolicy creditPolicy();

    CreditPolicy updateCreditPolicy(CreditLimits limits);

    Integrations integrations();
}
