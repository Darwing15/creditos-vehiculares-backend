package pe.sotomayor.creditos.settings.presentation.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.credit.application.policy.CreditInstallmentLimit;

import pe.sotomayor.creditos.settings.application.dto.SettingsValues.Company;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.CreditLimits;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.CreditPolicy;
import pe.sotomayor.creditos.settings.application.dto.SettingsValues.Integrations;
import pe.sotomayor.creditos.settings.application.usecase.SystemSettingsUseCase;

import java.util.Map;

/**
 * Expone los ajustes globales y el plazo vigente para quienes registran solicitudes.
 *
 * @author DarwinG
 */
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SystemSettingsController {
    private final SystemSettingsUseCase settings;
    private final CreditInstallmentLimit installmentLimit;

    @GetMapping("/company")
    public Company company() {
        return settings.company();
    }

    @PutMapping("/company")
    public Company updateCompany(@Valid @RequestBody Company request) {
        return settings.updateCompany(request);
    }

    @GetMapping("/credit-policy")
    public CreditPolicy creditPolicy() {
        return settings.creditPolicy();
    }

    @PutMapping("/credit-policy")
    public CreditPolicy updateCreditPolicy(@Valid @RequestBody CreditLimits request) {
        return settings.updateCreditPolicy(request);
    }

    @GetMapping("/credit-limits")
    public Map<String, Integer> creditLimits() {
        return Map.of("maxInstallments", installmentLimit.maximum());
    }

    @GetMapping("/integrations")
    public Integrations integrations() {
        return settings.integrations();
    }
}
