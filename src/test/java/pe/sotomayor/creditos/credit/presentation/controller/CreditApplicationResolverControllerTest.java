package pe.sotomayor.creditos.credit.presentation.controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.sotomayor.creditos.credit.application.dto.creditapplication.response.CreditApplicationResolverResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationResolverUseCase;

import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;

import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CreditApplicationResolverController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
class CreditApplicationResolverControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private GetCreditApplicationResolverUseCase useCase;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;

    @Test
    void shouldRejectAnonymousResolverLookup() throws Exception {

        /* Arrange */

        UUID code = createCode();

        /* Act and Assert */

        mvc.perform(get("/api/credit-applications/{code}/resolver", code))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(useCase);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:resolve")
    void shouldRejectResolverLookupWithoutReadPermission() throws Exception {

        /* Arrange */

        UUID code = createCode();

        /* Act and Assert */

        mvc.perform(get("/api/credit-applications/{code}/resolver", code))
                .andExpect(status().isForbidden());
        verifyNoInteractions(useCase);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldReturnOnlyResolverIdentityWhenReadIsAllowed() throws Exception {

        /* Arrange */

        UUID code = createCode();
        when(useCase.getResolver(code))
                .thenReturn(new CreditApplicationResolverResponse(42L, "ANA PEREZ"));

        /* Act and Assert */

        mvc.perform(get("/api/credit-applications/{code}/resolver", code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedBy").value(42))
                .andExpect(jsonPath("$.name").value("ANA PEREZ"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist());
        verify(useCase).getResolver(code);
        verifyNoMoreInteractions(useCase);
    }

    private UUID createCode() {
        return UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    }
}
