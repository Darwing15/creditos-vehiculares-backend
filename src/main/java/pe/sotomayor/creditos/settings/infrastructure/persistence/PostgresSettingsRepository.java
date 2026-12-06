package pe.sotomayor.creditos.settings.infrastructure.persistence;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import pe.sotomayor.creditos.credit.application.policy.CreditInstallmentLimit;

import pe.sotomayor.creditos.settings.domain.model.CompanySettings;
import pe.sotomayor.creditos.settings.domain.model.CreditPolicySettings;
import pe.sotomayor.creditos.settings.domain.repository.SettingsRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;

/**
 * Persiste las dos filas globales y audita al responsable de cada edicion.
 *
 * @author DarwinG
 */
@Repository
@RequiredArgsConstructor
public class PostgresSettingsRepository implements SettingsRepository, CreditInstallmentLimit {
    private final JdbcClient jdbc;

    @Override
    public CompanySettings company() {
        return jdbc.sql("SELECT legal_name, tax_id, fiscal_address, version FROM company_settings WHERE singleton = 1")
                .query(CompanySettings.class).single();
    }

    @Override
    public CreditPolicySettings policy() {
        return jdbc.sql("SELECT max_installments, version FROM credit_policy_settings WHERE singleton = 1")
                .query(CreditPolicySettings.class).single();
    }

    @Override
    public int maximum() {
        return policy().maxInstallments();
    }

    @Override
    public CompanySettings updateCompany(CompanySettings company, long actor) {
        return jdbc.sql("""
                        UPDATE company_settings
                        SET legal_name = :name, tax_id = :taxId, fiscal_address = :address,
                            version = version + 1, updated_at = now(), updated_by = :actor
                        WHERE singleton = 1 AND version = :version
                        RETURNING legal_name, tax_id, fiscal_address, version
                        """)
                .param("name", company.legalName())
                .param("taxId", company.taxId())
                .param("address", company.fiscalAddress())
                .param("version", company.version())
                .param("actor", actor)
                .query(CompanySettings.class).optional()
                .orElseThrow(PostgresSettingsRepository::conflict);
    }

    @Override
    public CreditPolicySettings updatePolicy(CreditPolicySettings policy, long actor) {
        return jdbc.sql("""
                        UPDATE credit_policy_settings
                        SET max_installments = :max, version = version + 1, updated_at = now(), updated_by = :actor
                        WHERE singleton = 1 AND version = :version
                        RETURNING max_installments, version
                        """)
                .param("max", policy.maxInstallments())
                .param("version", policy.version())
                .param("actor", actor)
                .query(CreditPolicySettings.class).optional()
                .orElseThrow(PostgresSettingsRepository::conflict);
    }

    private static ConflictException conflict() {
        return new ConflictException(ErrorCode.CONCURRENT_MODIFICATION,
                "Reload the settings before updating them");
    }
}
