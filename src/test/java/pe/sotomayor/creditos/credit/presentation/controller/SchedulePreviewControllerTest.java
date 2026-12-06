package pe.sotomayor.creditos.credit.presentation.controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.SchedulePreviewResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.PreviewScheduleUseCase;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SchedulePreviewController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
class SchedulePreviewControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PreviewScheduleUseCase service;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;

    @Test
    void shouldRejectAnonymousPreview() throws Exception {

        /* Arrange */

        UUID code = createCode();

        /* Act and Assert */

        mvc.perform(get("/api/credit-applications/{code}/schedule-preview", code))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:resolve")
    void shouldRejectPreviewWhenReadPermissionIsMissing() throws Exception {

        /* Arrange */

        UUID code = createCode();

        /* Act and Assert */

        mvc.perform(get("/api/credit-applications/{code}/schedule-preview", code))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldReturnScheduleWhenReadPermissionIsPresent() throws Exception {

        /* Arrange */

        UUID code = createCode();
        when(service.preview(code)).thenReturn(createResponse());

        /* Act and Assert */

        mvc.perform(get("/api/credit-applications/{code}/schedule-preview", code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationNumber").value("SOL-1"))
                .andExpect(jsonPath("$.installments[0].amount").value(100));
        verify(service).preview(code);
        verifyNoMoreInteractions(service);
    }

    private UUID createCode() {
        return UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    }

    private SchedulePreviewResponse createResponse() {
        var amount = new BigDecimal("100.00");
        var row = new SchedulePreviewResponse
                .InstallmentPreview(1, amount, BigDecimal.ZERO, amount, BigDecimal.ZERO);

        return new SchedulePreviewResponse(
                createCode(),
                "SOL-1",
                FinancingCurrency.PEN,
                amount,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                amount,
                List.of(row)
        );
    }
}
