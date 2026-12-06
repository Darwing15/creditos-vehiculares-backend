package pe.sotomayor.creditos.cash.presentation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.cash.application.dto.request.OpenCashSessionRequest;
import pe.sotomayor.creditos.cash.application.dto.response.CashSessionResponse;
import pe.sotomayor.creditos.cash.application.usecase.CloseCashSessionUseCase;
import pe.sotomayor.creditos.cash.application.usecase.ListCashSessionsUseCase;
import pe.sotomayor.creditos.cash.application.usecase.ListCashTransactionsUseCase;
import pe.sotomayor.creditos.cash.application.usecase.OpenCashSessionUseCase;
import pe.sotomayor.creditos.cash.application.usecase.RegisterCashTransactionUseCase;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;
import pe.sotomayor.creditos.shared.config.JacksonConfig;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CashController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, JacksonConfig.class})
class CashControllerTest {
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ListCashSessionsUseCase listSessions;
    @MockitoBean
    private ListCashTransactionsUseCase listTransactions;
    @MockitoBean
    private OpenCashSessionUseCase openSession;
    @MockitoBean
    private RegisterCashTransactionUseCase registerTransaction;
    @MockitoBean
    private CloseCashSessionUseCase closeSession;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;

    private static final String PATH = "/api/cash";
    private static final UUID REQUEST = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");

    @Test
    @WithMockUser(authorities = "cash:read")
    void shouldSerializeIsoTimestampsWhenListingSessions() throws Exception {

        /* Arrange */

        when(listSessions.list()).thenReturn(List.of(new CashSessionResponse(
                1,
                OffsetDateTime.parse("2026-11-17T17:00:00Z"),
                null,
                BigDecimal.TEN,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                null,
                null,
                0))
        );

        /* Act and Assert */

        mvc.perform(get(PATH)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].openedAt").value("2026-11-17T17:00:00Z"))
                .andExpect(jsonPath("$[0].expectedAmount").value(10));
    }

    @Test
    @WithMockUser(authorities = "cash:read")
    void shouldRejectWritesWhenUserCanOnlyRead() throws Exception {

        /* Act */

        for (String path : List.of("/sessions", "/sessions/1/movements", "/sessions/1/close")) {
            mvc.perform(post(PATH + path)).andExpect(status().isForbidden());
        }

        /* Assert */

        verifyNoInteractions(openSession, registerTransaction, closeSession);
    }

    @Test
    @WithMockUser(authorities = "cash:write")
    void shouldReadExactDecimalAmountWhenOpeningSession() throws Exception {

        /* Act and Assert */

        mvc.perform(post(PATH + "/sessions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"%s\",\"amount\":\"120.05\"}".formatted(REQUEST)))
                .andExpect(status().isNoContent());
        verify(openSession).open(new OpenCashSessionRequest(REQUEST, new BigDecimal("120.05")));
    }

    @Test
    @WithMockUser(authorities = "cash:write")
    void shouldRejectExcessPrecisionAndMissingArqueoVersion() throws Exception {

        /* Act and Assert */

        mvc.perform(post(PATH + "/sessions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"%s\",\"amount\":1.001}".formatted(REQUEST)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        mvc.perform(post(PATH + "/sessions/1/close").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"%s\",\"amount\":1.00}".formatted(REQUEST)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(openSession, closeSession);
    }

    @Test
    @WithMockUser(authorities = "cash:read")
    void shouldRejectNegativePageWhenListingTransactions() throws Exception {

        /* Act and Assert */

        mvc.perform(get(PATH + "/sessions/1/movements")
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(listTransactions);
    }
}
