package pe.sotomayor.creditos.reports.presentation.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardBranch;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;
import pe.sotomayor.creditos.reports.application.usecase.GetDashboardUseCase;
import pe.sotomayor.creditos.reports.application.usecase.ListDashboardPaymentsUseCase;

import pe.sotomayor.creditos.security.domain.model.enumeration.SecurityPermission;

import java.util.List;

/**
 * Expone sedes, indicadores e historial de cobranzas segun las autoridades de la sesion.
 *
 * @author DarwinG
 */
@RestController
@Validated
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private static final String BRANCH = "ALL|[1-9][0-9]{0,18}";

    private final GetDashboardUseCase dashboard;
    private final ListDashboardPaymentsUseCase payments;

    /**
     * Ofrece a lectores multisede el catalogo minimo para seleccionar una sede.
     */
    @GetMapping("/branches")
    public List<DashboardBranch> branches() {
        return dashboard.branches();
    }

    /**
     * @param branch         sede, ALL o ausente para usar la sesion
     * @param authentication identidad y permisos verificados por Spring Security
     * @return indicadores de los modulos que el usuario puede consultar
     */
    @GetMapping
    public DashboardResponse get(Authentication authentication,
                                 @RequestParam(required = false) @Pattern(regexp = BRANCH) String branch) {
        return dashboard.get(
                hasAuthority(authentication, SecurityPermission.CREDIT_APPLICATIONS_READ),
                hasAuthority(authentication, SecurityPermission.PAYMENTS_READ),
                branch
        );
    }

    /**
     * @param branch sede, ALL o ausente para usar la sesion
     * @param page   indice desde cero
     * @param size   numero maximo de pagos
     * @return historial de cobranzas de las sedes autorizadas
     */
    @GetMapping("/payments")
    public DashboardPaymentPage payments(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) @Pattern(regexp = BRANCH) String branch) {
        return payments.list(page, size, branch);
    }

    /**
     * Consulta exclusivamente las autoridades de la autenticación verificada.
     */
    private boolean hasAuthority(Authentication authentication, SecurityPermission permission) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> permission.authority().equals(authority.getAuthority()));
    }
}
