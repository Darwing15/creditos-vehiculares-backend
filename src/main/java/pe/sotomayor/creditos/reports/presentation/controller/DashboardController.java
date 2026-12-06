package pe.sotomayor.creditos.reports.presentation.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;
import pe.sotomayor.creditos.reports.application.usecase.GetDashboardUseCase;
import pe.sotomayor.creditos.reports.application.usecase.ListDashboardPaymentsUseCase;

import pe.sotomayor.creditos.security.domain.model.enumeration.SecurityPermission;

/**
 * Expone los indicadores y el historial de cobranzas segun las autoridades de la sesion.
 *
 * @author DarwinG
 */
@RestController
@Validated
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final GetDashboardUseCase dashboard;
    private final ListDashboardPaymentsUseCase payments;

    /**
     * @param authentication identidad y permisos verificados por Spring Security
     * @return indicadores de los modulos que el usuario puede consultar
     */
    @GetMapping
    public DashboardResponse get(Authentication authentication) {
        return dashboard.get(
                hasAuthority(authentication, SecurityPermission.CREDIT_APPLICATIONS_READ),
                hasAuthority(authentication, SecurityPermission.PAYMENTS_READ)
        );
    }

    /**
     * @param page indice desde cero
     * @param size numero maximo de pagos
     * @return historial de cobranzas de la sucursal
     */
    @GetMapping("/payments")
    public DashboardPaymentPage payments(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return payments.list(page, size);
    }

    private boolean hasAuthority(Authentication authentication, SecurityPermission permission) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> permission.authority().equals(authority.getAuthority()));
    }
}
