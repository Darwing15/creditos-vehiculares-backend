package pe.sotomayor.creditos.payments.presentation.controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.request.RegisterPaymentRequest;
import pe.sotomayor.creditos.payments.application.dto.response.CollectionPage;
import pe.sotomayor.creditos.payments.application.dto.response.UpcomingPage;
import pe.sotomayor.creditos.payments.application.dto.response.PaymentResponse;
import pe.sotomayor.creditos.payments.application.usecase.ListCollectionsUseCase;
import pe.sotomayor.creditos.payments.application.usecase.RegisterPaymentUseCase;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;

import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@WebMvcTest(CollectionController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
class CollectionControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;
    @MockitoBean
    private ListCollectionsUseCase collections;
    @MockitoBean
    private RegisterPaymentUseCase payments;

    @Test
    @WithMockUser(authorities = "payments:read")
    void shouldListCollectionsWithReadPermission() throws Exception {

        /* Arrange */

        when(collections.list("", CollectionBand.ALL, 0, 20))
                .thenReturn(new CollectionPage(LocalDate.of(2026, 11, 17), List.of(), 0, List.of()));

        /* Act */

        var response = mvc.perform(get("/api/collections")).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"totalElements\":0", "\"date\":\"2026-11-17\"");
    }

    @Test
    @WithMockUser(authorities = "payments:read")
    void shouldDenyPaymentWithReadPermissionOnly() throws Exception {

        /* Arrange */

        var request = post("/api/collections/86726972-1a6a-4e0f-937e-2ae4906146f1/installments/1/payments");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(payments);
    }

    @Test
    @WithMockUser(authorities = "payments:write")
    void shouldRegisterUsingTheWritePermission() throws Exception {

        /* Arrange */

        var creditCode = UUID.fromString("86726972-1a6a-4e0f-937e-2ae4906146f1");
        var requestId = UUID.fromString("4e1e0c31-7724-4e94-9f49-fee75615cb5f");
        var paidAt = OffsetDateTime.parse("2026-11-17T16:00:00Z");
        var amount = new BigDecimal("25.50");
        var receipt = new PaymentResponse(UUID.randomUUID(), amount, BigDecimal.ZERO,
                FinancingCurrency.PEN, PaymentMethod.CASH, paidAt);
        when(payments.register(creditCode, 1, new RegisterPaymentRequest(requestId, amount, PaymentMethod.CASH, null)))
                .thenReturn(receipt);

        /* Act */

        var response = mvc.perform(post("/api/collections/{creditCode}/installments/1/payments", creditCode)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"requestId":"4e1e0c31-7724-4e94-9f49-fee75615cb5f","amount":"25.50","method":"CASH"}
                        """)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus())
                .isEqualTo(200);
        assertThat(response.getContentAsString())
                .contains(receipt.code().toString(), "2026-11-17T16:00:00Z");
    }

    /**
     * Solo el permiso de lectura de pagos habilita la campana.
     */
    @Test
    @WithMockUser(authorities = {"payments:write", "dashboard:all-branches"})
    void shouldProtectUpcomingNotices() throws Exception {

        /* Arrange */

        var request = get("/api/collections/upcoming");

        /* Act */

        var response = mvc.perform(request)
                .andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus())
                .isEqualTo(403);
        verifyNoInteractions(collections);
    }

    /**
     * La peticion del contador omite los detalles y limita el tamaño de la lista.
     */
    @Test
    @WithMockUser(authorities = "payments:read")
    void shouldExposeOnlyTheRequestedNoticePage() throws Exception {

        /* Arrange */

        when(collections.upcoming(0, 0))
                .thenReturn(new UpcomingPage(LocalDate.of(2026, 11, 17), List.of(), 7));

        /* Act */

        var badge = mvc.perform(get("/api/collections/upcoming")
                        .param("size", "0"))
                .andReturn().getResponse();
        var invalid = mvc.perform(get("/api/collections/upcoming")
                        .param("size", "51"))
                .andReturn().getResponse();

        /* Assert */

        assertThat(badge.getStatus())
                .isEqualTo(200);
        assertThat(badge.getContentAsString())
                .contains("\"totalElements\":7", "\"items\":[]");
        assertThat(invalid.getStatus())
                .isEqualTo(400);
    }
}
