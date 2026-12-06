package pe.sotomayor.creditos.settings.application.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import pe.sotomayor.creditos.credit.domain.service.CreditMoratoryPolicy;
import pe.sotomayor.creditos.credit.domain.service.DefaultCreditCalculator;

import pe.sotomayor.creditos.customers.domain.service.IdentityLookupPolicy;

import pe.sotomayor.creditos.settings.application.dto.SettingsValues.Company;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.CreditLimits;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.CreditPolicy;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.Integrations;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.RateBand;
import pe.sotomayor.creditos.settings.application.usecase.SystemSettingsUseCase;

import pe.sotomayor.creditos.settings.domain.model.CompanySettings;
import pe.sotomayor.creditos.settings.domain.model.CreditPolicySettings;
import pe.sotomayor.creditos.settings.domain.repository.SettingsRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.util.Locale;

/**
 * Administra los datos fiscales y el limite operativo, y consulta el estado local de Factiliza.
 *
 * @author DarwinG
 */
@Service
@RequiredArgsConstructor
public class SystemSettingsService implements SystemSettingsUseCase {
    private static final Locale PERU = Locale.forLanguageTag("es-PE");

    private final SettingsRepository repository;
    private final CurrentUserProvider currentUser;
    private final IdentityLookupPolicy identityLookup;

    @Override
    public Company company() {
        return toCompany(repository.company());
    }

    @Override
    public Company updateCompany(Company company) {
        var settings = new CompanySettings(normalize(company.legalName(), 180), company.taxId(),
                normalize(company.fiscalAddress(), 250), company.version());
        return toCompany(repository.updateCompany(settings, currentUser.getCurrentUserId()));
    }

    @Override
    public CreditPolicy creditPolicy() {
        return toPolicy(repository.policy());
    }

    @Override
    public CreditPolicy updateCreditPolicy(CreditLimits limits) {
        return toPolicy(repository.updatePolicy(
                new CreditPolicySettings(
                        limits.maxInstallments(),
                        limits.version()),
                currentUser.getCurrentUserId()));
    }

    @Override
    public Integrations integrations() {
        return new Integrations(identityLookup.enabled());
    }

    private static String normalize(String input, int maximumLength) {
        String value = input.strip().toUpperCase(PERU);
        if (value.length() > maximumLength || value.chars().anyMatch(Character::isISOControl)) {
            throw new ValidationException(ErrorCode.VALIDATION_ERROR, "Invalid company data");
        }
        return value;
    }

    private static Company toCompany(CompanySettings company) {
        return new Company(
                company.legalName(),
                company.taxId(),
                company.fiscalAddress(),
                company.version());
    }

    private static CreditPolicy toPolicy(CreditPolicySettings policy) {
        return new CreditPolicy(
                policy.maxInstallments(),
                policy.version(),
                DefaultCreditCalculator.INTEREST_FREE_INSTALLMENTS,
                CreditMoratoryPolicy.PROVISIONAL_DAILY_RATE,
                DefaultCreditCalculator.COMPENSATORY_BANDS.stream()
                        .map(band -> new RateBand(band.upperExclusive(), band.monthlyRate())).toList());
    }
}
