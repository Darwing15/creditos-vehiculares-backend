package pe.sotomayor.creditos.reports.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.reports.application.dto.response.DashboardPaymentPage;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse;
import pe.sotomayor.creditos.reports.application.dto.response.DashboardResponse.CreditOverview;

import pe.sotomayor.creditos.reports.application.usecase.GetDashboardUseCase;
import pe.sotomayor.creditos.reports.application.usecase.ListDashboardPaymentsUseCase;

import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@WebMvcTest(DashboardController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
class DashboardControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;
    @MockitoBean
    private GetDashboardUseCase dashboard;
    @MockitoBean
    private ListDashboardPaymentsUseCase payments;

    /**
     * Obtiene los permisos de Spring Security y usa por defecto la sede de la sesion.
     */
    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldExposeOnlyCreditMetricsWhenTheActorCanReadCredit() throws Exception {

        /* Arrange */

        when(dashboard.get(true, false, null))
                .thenReturn(new DashboardResponse(
                        LocalDate.of(2026, 11, 30), new CreditOverview(4, 9, List.of()), null));

        /* Act */

        var response = mvc.perform(get("/api/dashboard")
                        .param("canReadCollections", "true"))
                .andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(200);
        var body = json.readTree(response.getContentAsString());
        assertThat(body.path("date").asText()).isEqualTo("2026-11-30");
        assertThat(body.path("credit").path("activeCredits").asLong()).isEqualTo(4);
        assertThat(body.path("collections").isNull()).isTrue();
    }

    @Test
    void shouldRequireAuthenticationForTheSummary() throws Exception {

        /* Arrange */

        var request = get("/api/dashboard");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(401);
        verifyNoInteractions(dashboard);
    }

    @Test
    @WithMockUser(authorities = "payments:write")
    void shouldRejectTheSummaryWhenTheActorOnlyHasWritePermission() throws Exception {

        /* Arrange */

        var request = get("/api/dashboard");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(dashboard);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldRejectPaymentHistoryWithoutPaymentReadPermission() throws Exception {

        /* Arrange */

        var request = get("/api/dashboard/payments");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(payments);
    }

    /**
     * Conserva la paginacion de pagos sin un filtro de sede explicito.
     */
    @Test
    @WithMockUser(authorities = "payments:read")
    void shouldReturnPaymentPaginationWhenTheActorCanReadPayments() throws Exception {

        /* Arrange */

        when(payments.list(2, 10, null))
                .thenReturn(new DashboardPaymentPage(List.of(), 20));

        /* Act */

        var response = mvc.perform(get("/api/dashboard/payments")
                        .param("page", "2")
                        .param("size", "10"))
                .andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(200);
        var body = json.readTree(response.getContentAsString());
        assertThat(body.path("totalElements").asLong()).isEqualTo(20);
        assertThat(body.path("items").isArray()).isTrue();
        assertThat(body.path("items").isEmpty()).isTrue();
    }

    @Test
    @WithMockUser(authorities = "payments:read")
    void shouldRejectPaymentPageSizesAboveTheLimit() throws Exception {

        /* Arrange */

        var request = get("/api/dashboard/payments")
                .param("size", "101");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(400);
        verifyNoInteractions(payments);
    }

    /**
     * El catalogo de sedes no esta disponible para un lector local.
     */
    @Test
    @WithMockUser(authorities = {"payments:read", "security:branches:read"})
    void shouldProtectBranchOptions() throws Exception {
        /* Arrange */
        var request = get("/api/dashboard/branches");

        /* Act */
        var result = mvc.perform(request).andReturn().getResponse();

        /* Assert */
        assertThat(result.getStatus()).isEqualTo(403);
        verifyNoInteractions(dashboard);
    }

    /**
     * La autorizacion multisede no concede por si sola lectura de datos comerciales.
     */
    @Test
    @WithMockUser(authorities = "dashboard:all-branches")
    void shouldRequireModuleReadPermission() throws Exception {
        /* Arrange */
        var request = get("/api/dashboard/branches");

        /* Act */
        var result = mvc.perform(request).andReturn().getResponse();

        /* Assert */
        assertThat(result.getStatus()).isEqualTo(403);
        verifyNoInteractions(dashboard);
    }

    /**
     * Rechaza selecciones no validas antes de consultar los indicadores.
     */
    @Test
    @WithMockUser(authorities = {"payments:read", "dashboard:all-branches"})
    void shouldRejectInvalidScope() throws Exception {
        /* Arrange */
        var request = get("/api/dashboard").param("branch", "-1");

        /* Act */
        var result = mvc.perform(request).andReturn().getResponse();

        /* Assert */
        assertThat(result.getStatus()).isEqualTo(400);
        verifyNoInteractions(dashboard);
    }
}
