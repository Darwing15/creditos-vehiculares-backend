package pe.sotomayor.creditos.credit.presentation.controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.credit.application.usecase.creditapplication.FormalizeCreditUseCase;
import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizedCreditResponse;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.shared.config.JacksonConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;

import static org.mockito.ArgumentMatchers.any;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@WebMvcTest(FormalizedCreditController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, JacksonConfig.class})
class FormalizedCreditControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private FormalizeCreditUseCase useCase;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;
    private static final String PATH = "/api/credit-applications/550e8400-e29b-41d4-a716-446655440001/formalized-credit";

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldSerializeDatesAsIsoStringsWhenReadingSavedCredit() throws Exception {

        /* Arrange */

        var response = createCreditResponse();
        when(useCase.get(response.applicationCode())).thenReturn(response);

        /* Act */

        var result = mvc.perform(get(PATH));

        /* Assert */

        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.contractSignedAt").value("2025-01-15T15:00:00Z"))
                .andExpect(jsonPath("$.installments[0].dueDate").value("2025-02-15"));
        verify(useCase).get(response.applicationCode());
        verifyNoMoreInteractions(useCase);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldRejectFormalizationWhenUserOnlyHasReadPermission() throws Exception {

        /* Arrange */

        String payload = createPayload(true);

        /* Act and Assert */

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                .content(payload)).andExpect(status().isForbidden());
        verifyNoInteractions(useCase);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:resolve")
    void shouldRejectUnsignedContractWhenConfirmationIsFalse() throws Exception {

        /* Arrange */

        String payload = createPayload(false);

        /* Act and Assert */

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                .content(payload)).andExpect(status().isBadRequest());
        verifyNoInteractions(useCase);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:resolve")
    void shouldAllowFormalizationWhenUserHasResolvePermission() throws Exception {

        /* Arrange */

        String payload = createPayload(true);
        when(useCase.formalize(any(), any())).thenReturn(createCreditResponse());

        /* Act and Assert */

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                .content(payload)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contractSignedAt").value("2025-01-15T15:00:00Z"))
                .andExpect(jsonPath("$.installments[0].dueDate").value("2025-02-15"));
        verify(useCase).formalize(any(), any());
        verifyNoMoreInteractions(useCase);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:resolve")
    void shouldRejectCreditReadWhenReadPermissionIsMissing() throws Exception {

        /* Act and Assert */

        mvc.perform(get(PATH)).andExpect(status().isForbidden());
        verifyNoInteractions(useCase);
    }

    private String createPayload(boolean confirmed) {
        return "{\"contractSignedAt\":\"2025-01-15T15:00:00Z\",\"firstDueDate\":\"2025-02-15\",\"signedContractConfirmed\":" + confirmed + "}";
    }

    private FormalizedCreditResponse createCreditResponse() {
        var amount = new BigDecimal("100.00");
        var row = new FormalizedCreditResponse.InstallmentResponse(1, LocalDate.of(2025, 2, 15),
                amount, BigDecimal.ZERO, amount, BigDecimal.ZERO, amount);
        return new FormalizedCreditResponse(UUID.randomUUID(), "CR-1",
                UUID.fromString("550e8400-e29b-41d4-a716-446655440001"), FinancingCurrency.PEN,
                amount, BigDecimal.ZERO, BigDecimal.ONE, OffsetDateTime.parse("2025-01-15T15:00:00Z"),
                CreditStatus.ACTIVE, List.of(row));
    }
}
