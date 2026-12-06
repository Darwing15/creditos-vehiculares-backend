package pe.sotomayor.creditos.credit.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import pe.sotomayor.creditos.credit.application.service.billing.BillingBuyerLookupService;
import pe.sotomayor.creditos.credit.application.service.billing.BillingDraftService;
import pe.sotomayor.creditos.credit.application.service.billing.BillingPreviewService;
import pe.sotomayor.creditos.credit.domain.model.entity.Credit;
import pe.sotomayor.creditos.credit.domain.model.entity.Installment;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.BuyerDocumentType;
import pe.sotomayor.creditos.credit.domain.model.valueobject.BillingDraft.Type;
import pe.sotomayor.creditos.credit.domain.repository.BillingDraftRepository;
import pe.sotomayor.creditos.credit.domain.repository.CreditRepository;
import pe.sotomayor.creditos.credit.domain.repository.InstallmentRepository;
import pe.sotomayor.creditos.customers.domain.exception.IdentityLookupException;
import pe.sotomayor.creditos.customers.domain.model.entity.Customer;
import pe.sotomayor.creditos.customers.domain.model.enumeration.CustomerDocumentType;
import pe.sotomayor.creditos.customers.domain.repository.CustomerRepository;
import pe.sotomayor.creditos.customers.domain.service.IdentityLookupBudget;
import pe.sotomayor.creditos.customers.domain.service.IdentityLookupPolicy;
import pe.sotomayor.creditos.customers.domain.service.IdentityLookupProvider;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityConfig;
import pe.sotomayor.creditos.security.infrastructure.security.config.SecurityErrorHandler;
import pe.sotomayor.creditos.security.infrastructure.security.jwt.JwtService;
import pe.sotomayor.creditos.security.infrastructure.security.service.CustomUserDetailsService;
import pe.sotomayor.creditos.settings.domain.model.CompanySettings;
import pe.sotomayor.creditos.settings.domain.repository.SettingsRepository;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;
import pe.sotomayor.creditos.vehicles.domain.model.entity.Vehicle;
import pe.sotomayor.creditos.vehicles.domain.repository.VehicleRepository;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@WebMvcTest(BillingPreviewController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, BillingPreviewService.class,
        BillingBuyerLookupService.class, BillingDraftService.class})
class BillingPreviewControllerTest {
    private static final UUID CODE = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    private static final String PATH = "/api/credits/" + CODE + "/billing-preview";
    private static final String LOOKUP_PATH = PATH + "/buyer-lookups";
    private static final String DRAFT_PATH = "/api/credits/" + CODE + "/billing-draft";
    private static final String RUC = "20999999999";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private JwtService jwt;
    @MockitoBean
    private CustomUserDetailsService users;
    @MockitoBean
    private CurrentBranchProvider branches;
    @MockitoBean
    private CreditRepository credits;
    @MockitoBean
    private InstallmentRepository installments;
    @MockitoBean
    private CustomerRepository customers;
    @MockitoBean
    private VehicleRepository vehicles;
    @MockitoBean
    private SettingsRepository settings;
    @MockitoBean
    private BillingDraftRepository drafts;
    @MockitoBean
    private CurrentUserProvider actor;
    @MockitoBean
    private IdentityLookupPolicy lookupPolicy;
    @MockitoBean
    private IdentityLookupBudget budget;
    @MockitoBean
    private IdentityLookupProvider provider;
    @MockitoBean
    private Clock clock;

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldShowPendingBalanceWhenLastNumberedInstallmentIsPaidFirst() throws Exception {

        /* Arrange */

        givenCredit(CreditStatus.ACTIVE, createInstallment("420.00"), createInstallment("0.00"));
        var customer = createCustomer();
        var vehicle = createVehicle();
        when(customers.findByIdAndBranchId(71L, 2L)).thenReturn(Optional.of(customer));
        when(vehicles.findByIdAndBranchId(81L, 2L)).thenReturn(Optional.of(vehicle));

        /* Act */

        var response = mvc.perform(get(PATH)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");

        var body = json.readTree(response.getContentAsByteArray());
        assertThat(body.path("currency").asText()).isEqualTo("USD");
        assertThat(body.path("vehiclePrice").decimalValue()).isEqualByComparingTo("6500.00");
        assertThat(body.path("agreedDownPayment").decimalValue()).isEqualByComparingTo("1500.00");
        assertThat(body.path("remainingInstallmentBalance").decimalValue()).isEqualByComparingTo("420.00");
        assertThat(body.path("settled").asBoolean(true)).isFalse();
        assertThat(body.at("/buyer/documentType").asText()).isEqualTo("CE");
        assertThat(body.at("/vehicle/description").asText()).isEqualTo("MOTO MARCA MODELO");
        assertThat(body.at("/company/legalName").asText()).isEqualTo("EMPRESA DE PRUEBA");
        assertThat(body.path("draft").isNull()).isTrue();
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldShowLiquidationWhenEveryInstallmentHasBeenPaid() throws Exception {

        /* Arrange */

        givenCredit(CreditStatus.PAID_OFF, createInstallment("0.00"), createInstallment("0.00"));

        /* Act */

        var response = mvc.perform(get(PATH)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        var body = json.readTree(response.getContentAsByteArray());
        var balance = body.path("remainingInstallmentBalance");
        assertThat(balance.isNumber()).isTrue();
        assertThat(balance.decimalValue()).isZero();
        assertThat(body.path("settled").asBoolean()).isTrue();
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldLeaveTotalUndeterminedWhenHistoricalScheduleIsIncomplete() throws Exception {

        /* Arrange */

        givenCredit(CreditStatus.PAID_OFF, createInstallment("0.00"));

        /* Act */

        var response = mvc.perform(get(PATH)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        var body = json.readTree(response.getContentAsByteArray());
        assertThat(body.hasNonNull("remainingInstallmentBalance")).isFalse();
        assertThat(body.path("settled").asBoolean(true)).isFalse();
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldHideCreditWhenItBelongsToAnotherBranch() throws Exception {

        /* Arrange */

        when(branches.getCurrentBranchId()).thenReturn(9L);

        /* Act */

        var response = mvc.perform(get(PATH)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        verify(credits).findByCreditCodeAndBranchId(CODE, 9L);
        verifyNoInteractions(installments, customers, vehicles, settings);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read"})
    void shouldDenyPreviewWhenInventoryReadPermissionIsMissing() throws Exception {

        /* Arrange */

        var request = get(PATH);

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        verifyNoInteractions(branches, credits);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldReturnBuyerNameWhenLookupIsAllowed() throws Exception {

        /* Arrange */

        var now = Instant.parse("2026-11-30T15:00:00Z");
        givenLookupCredit();
        when(lookupPolicy.enabled()).thenReturn(true);
        when(actor.getCurrentUserId()).thenReturn(7L);
        when(clock.instant()).thenReturn(now);
        when(provider.lookupRuc(RUC)).thenReturn("COMPRADOR DEMO S.A.C.");

        /* Act */

        var response = mvc.perform(createBuyerLookupRequest(RUC)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(json.readTree(response.getContentAsByteArray())).isEqualTo(
                json.readTree("""
                        {"ruc":"20999999999","legalName":"COMPRADOR DEMO S.A.C."}
                        """));
        var calls = inOrder(budget, provider);
        calls.verify(budget).reserve(7L, now);
        calls.verify(provider).lookupRuc(RUC);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldRejectLookupWhenRucHasAnInvalidFormat() throws Exception {

        /* Arrange */

        var request = createBuyerLookupRequest("2099999999X");

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        verifyNoInteractions(credits, budget, provider);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldRejectLookupWhenCreditBelongsToAnotherBranch() throws Exception {

        /* Arrange */

        when(branches.getCurrentBranchId()).thenReturn(9L);

        /* Act */

        var response = mvc.perform(createBuyerLookupRequest(RUC)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        verify(credits).findByCreditCodeAndBranchId(CODE, 9L);
        verifyNoInteractions(lookupPolicy, budget, provider);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "vehicles:read"})
    void shouldRejectLookupWhenCustomerReadPermissionIsMissing() throws Exception {

        /* Arrange */

        var request = createBuyerLookupRequest(RUC);

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        verifyNoInteractions(credits, budget, provider);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldSkipExternalCallWhenLookupIsDisabled() throws Exception {

        /* Arrange */

        givenLookupCredit();
        when(lookupPolicy.enabled()).thenReturn(false);

        /* Act */

        var response = mvc.perform(createBuyerLookupRequest(RUC)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        var body = json.readTree(response.getContentAsByteArray());
        assertThat(body.path("errorCode").asText()).isEqualTo("IDENTITY_LOOKUP_DISABLED");
        verifyNoInteractions(budget, provider);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldSkipExternalCallWhenSharedBudgetIsExhausted() throws Exception {

        /* Arrange */

        var now = Instant.parse("2026-11-30T15:00:00Z");
        givenLookupCredit();
        when(lookupPolicy.enabled()).thenReturn(true);
        when(actor.getCurrentUserId()).thenReturn(7L);
        when(clock.instant()).thenReturn(now);
        doThrow(IdentityLookupException.quota()).when(budget).reserve(7L, now);

        /* Act */

        var response = mvc.perform(createBuyerLookupRequest(RUC)).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        var body = json.readTree(response.getContentAsByteArray());
        assertThat(body.path("errorCode").asText()).isEqualTo("IDENTITY_QUOTA_EXHAUSTED");
        verifyNoInteractions(provider);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read", "credit-applications:resolve"})
    void shouldSaveDraftWhenFacturaHasReviewedBuyerDetails() throws Exception {

        /* Arrange */

        givenCredit(CreditStatus.ACTIVE);
        var draft = new BillingDraft(Type.FACTURA, BuyerDocumentType.RUC, RUC, "COMPRADOR DEMO S.A.C.", 1);
        when(actor.getCurrentUserId()).thenReturn(7L);
        when(drafts.append(10L, draft, 7L)).thenReturn(true);
        var request = createInvoiceDraftRequest("  COMPRADOR DEMO S.A.C.  ", null);

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(json.readTree(response.getContentAsByteArray()).path("buyerName").asText())
                .isEqualTo(draft.buyerName());
        verify(drafts).append(10L, draft, 7L);
        verifyNoInteractions(provider);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read", "credit-applications:resolve"})
    void shouldReportConflictWhenAnotherSaveClaimsTheSameRevision() throws Exception {

        /* Arrange */

        givenCredit(CreditStatus.ACTIVE);
        when(actor.getCurrentUserId()).thenReturn(7L);
        var request = createInvoiceDraftRequest("COMPRADOR DEMO S.A.C.", null);

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(json.readTree(response.getContentAsByteArray()).path("errorCode").asText())
                .isEqualTo("CONCURRENT_MODIFICATION");
        verify(drafts).append(10L, new BillingDraft(Type.FACTURA, BuyerDocumentType.RUC, RUC,
                "COMPRADOR DEMO S.A.C.", 1), 7L);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read"})
    void shouldRejectSaveWhenOperatorOnlyHasReadPermissions() throws Exception {

        /* Arrange */

        var request = createInvoiceDraftRequest("COMPRADOR DEMO S.A.C.", null);

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        verifyNoInteractions(credits, drafts);
    }

    @Test
    @WithMockUser(authorities = {"credit-applications:read", "customers:read", "vehicles:read", "credit-applications:resolve"})
    void shouldRejectSaveWhenCreditBelongsToAnotherBranch() throws Exception {

        /* Arrange */

        when(branches.getCurrentBranchId()).thenReturn(9L);
        var request = createInvoiceDraftRequest("COMPRADOR DEMO S.A.C.", null);

        /* Act */

        var response = mvc.perform(request).andReturn().getResponse();

        /* Assert */

        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        verify(credits).findByCreditCodeAndBranchId(CODE, 9L);
        verifyNoInteractions(drafts, actor);
    }

    private static MockHttpServletRequestBuilder createInvoiceDraftRequest(String name, Integer version) {
        return put(DRAFT_PATH).contentType(MediaType.APPLICATION_JSON).content("""
                {"type":"FACTURA","buyerRuc":"%s","buyerName":"%s","expectedVersion":%s}
                """.formatted(RUC, name, version));
    }

    private void givenLookupCredit() {
        var credit = mock(Credit.class);
        when(branches.getCurrentBranchId()).thenReturn(2L);
        when(credits.findByCreditCodeAndBranchId(CODE, 2L)).thenReturn(Optional.of(credit));
    }

    private static MockHttpServletRequestBuilder createBuyerLookupRequest(String ruc) {
        return post(LOOKUP_PATH).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"ruc":"%s"}
                        """.formatted(ruc));
    }

    private void givenCredit(CreditStatus status, Installment... rows) {
        var credit = createCredit(status);
        when(branches.getCurrentBranchId()).thenReturn(2L);
        when(credits.findByCreditCodeAndBranchId(CODE, 2L)).thenReturn(Optional.of(credit));
        when(installments.findAllByCreditIdOrderByInstallmentNumberAsc(10L)).thenReturn(List.of(rows));
        when(settings.company()).thenReturn(new CompanySettings("EMPRESA DE PRUEBA", "20999999999", "LIMA", 0));
    }

    private static Credit createCredit(CreditStatus status) {
        var credit = mock(Credit.class);
        when(credit.getId()).thenReturn(10L);
        when(credit.getCreditNumber()).thenReturn("CR-1");
        when(credit.getCustomerId()).thenReturn(71L);
        when(credit.getVehicleId()).thenReturn(81L);
        when(credit.getCurrency()).thenReturn(FinancingCurrency.USD);
        when(credit.getVehiclePrice()).thenReturn(new BigDecimal("6500.00"));
        when(credit.getDownPayment()).thenReturn(new BigDecimal("1500.00"));
        when(credit.getFinancedAmount()).thenReturn(new BigDecimal("5000.00"));
        when(credit.getInstallmentCount()).thenReturn(2);
        when(credit.getStatus()).thenReturn(status);
        return credit;
    }

    private static Customer createCustomer() {
        var customer = mock(Customer.class);
        when(customer.getFullName()).thenReturn("CLIENTE DE PRUEBA");
        when(customer.getDocumentType()).thenReturn(CustomerDocumentType.CE);
        when(customer.getDocumentNumber()).thenReturn("CE123456");
        return customer;
    }

    private static Vehicle createVehicle() {
        var vehicle = mock(Vehicle.class);
        when(vehicle.getVehicleType()).thenReturn("MOTO");
        when(vehicle.getBrand()).thenReturn("MARCA");
        when(vehicle.getModel()).thenReturn("MODELO");
        when(vehicle.getChassisNumber()).thenReturn("CHASIS-1");
        return vehicle;
    }

    private static Installment createInstallment(String balance) {
        var installment = mock(Installment.class);
        when(installment.getBalance()).thenReturn(new BigDecimal(balance));
        return installment;
    }
}
