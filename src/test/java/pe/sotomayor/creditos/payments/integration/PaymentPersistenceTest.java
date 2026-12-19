package pe.sotomayor.creditos.payments.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizeCreditRequest;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.FormalizeCreditUseCase;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;

import pe.sotomayor.creditos.payments.application.dto.request.CollectionBand;
import pe.sotomayor.creditos.payments.application.dto.request.RegisterPaymentRequest;
import pe.sotomayor.creditos.payments.application.usecase.ListCollectionsUseCase;
import pe.sotomayor.creditos.payments.application.usecase.RegisterPaymentUseCase;
import pe.sotomayor.creditos.payments.domain.model.enumeration.PaymentMethod;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Import(PostgresTestContainer.class)
class PaymentPersistenceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 17);

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private FormalizeCreditUseCase formalizations;
    @Autowired
    private RegisterPaymentUseCase payments;
    @Autowired
    private ListCollectionsUseCase collections;
    @MockitoBean
    private CurrentBranchProvider branches;
    @MockitoBean
    private CurrentUserProvider users;
    @MockitoBean
    private Clock clock;

    private long branchId;
    private long userId;

    @BeforeEach
    void arrangeBranchAndClock() {
        branchId = createBranch();
        userId = jdbc.queryForObject("select id from users where email = 'admin@example.invalid'", Long.class);
        when(branches.getCurrentBranchId()).thenReturn(branchId);
        when(users.getCurrentUserId()).thenReturn(userId);
        /* En UTC ya es el dia siguiente; en Lima todavia es el 17. */
        var fixedClock = Clock.fixed(Instant.parse("2026-11-18T02:00:00Z"), ZoneOffset.UTC);
        when(clock.withZone(any())).thenAnswer(call -> fixedClock.withZone(call.getArgument(0)));
        when(clock.instant()).thenReturn(fixedClock.instant());
        when(clock.getZone()).thenReturn(fixedClock.getZone());
    }

    @Test
    void shouldListOnlyDueInstallmentsForTheCurrentBranchAndKeepTotalsAcrossFilters() {

        /* Arrange */

        var overdue = createCredit("ROSA QUISPE", FinancingCurrency.PEN, TODAY.minusDays(5));
        var dueToday = createCredit("LUIS SILVA", FinancingCurrency.USD, TODAY);
        createCredit("ADELA", FinancingCurrency.PEN, TODAY.plusDays(1));
        long otherBranch = createBranch();
        when(branches.getCurrentBranchId()).thenReturn(otherBranch);
        createCredit("ROSA DE OTRA SUCURSAL", FinancingCurrency.PEN, TODAY.minusDays(5));
        when(branches.getCurrentBranchId()).thenReturn(branchId);

        /* Act */

        var first = collections.list("", CollectionBand.ALL, 0, 1);
        var second = collections.list("", CollectionBand.ALL, 1, 1);
        var filtered = collections.list("rosa", CollectionBand.LIGHT, 0, 20);

        /* Assert */

        assertThat(first.date()).isEqualTo(TODAY);
        assertThat(first.totalElements()).isEqualTo(2);
        assertThat(first.items()).singleElement().satisfies(item -> {
            assertThat(item.creditCode()).isEqualTo(overdue);
            assertThat(item.daysOverdue()).isEqualTo(5);
        });
        assertThat(second.items()).singleElement()
                .satisfies(item -> assertThat(item.creditCode()).isEqualTo(dueToday));
        assertThat(filtered.totalElements()).isEqualTo(1);
        assertThat(filtered.totals()).containsExactlyElementsOf(first.totals());
        assertThat(filtered.totals()).anySatisfy(total -> {
            assertThat(total.currency()).isEqualTo(FinancingCurrency.PEN);
            assertThat(total.overdueBalance()).isEqualByComparingTo("5000.00");
        }).anySatisfy(total -> {
            assertThat(total.currency()).isEqualTo(FinancingCurrency.USD);
            assertThat(total.dueToday()).isEqualTo(1);
        });
    }

    @Test
    void shouldApplyPartialAndFinalPaymentsAndReturnTheOriginalReceiptOnRetry() {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.USD, TODAY);
        var partialRequest = transfer("100.25");

        /* Act */

        var partial = payments.register(credit, 1, partialRequest);
        var finalPayment = payments.register(credit, 1, transfer("4899.75"));
        var replay = payments.register(credit, 1, partialRequest);
        var summary = collections.list("", CollectionBand.ALL, 0, 20);

        /* Assert */

        assertThat(partial.balanceAfter()).isEqualByComparingTo("4899.75");
        assertThat(finalPayment.balanceAfter()).isEqualByComparingTo("0.00");
        assertThat(replay).isEqualTo(partial);
        assertThat(jdbc.queryForObject("select status::text from credits where credit_code = ?", String.class, credit))
                .isEqualTo("PAID_OFF");
        assertThat(summary.items()).isEmpty();
        assertThat(summary.totals()).singleElement().satisfies(total -> {
            assertThat(total.currency()).isEqualTo(FinancingCurrency.USD);
            assertThat(total.recoveredToday()).isEqualByComparingTo("5000.00");
        });
    }

    @Test
    void shouldLeaveTheBalanceUnchangedWhenCashIsClosedAndRegisterOneIncomeAfterOpening() {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.PEN, TODAY);
        var request = new RegisterPaymentRequest(UUID.randomUUID(), new BigDecimal("25.50"), PaymentMethod.CASH, null);

        /* Act */

        var failure = catchThrowableOfType(() -> payments.register(credit, 1, request), ConflictException.class);
        var balanceBeforeOpening = collections.list("", CollectionBand.ALL, 0, 20).items().getFirst().balance();
        long cashSession = jdbc.queryForObject("""
                insert into cash_sessions(branch_id, opened_by, opening_amount, opening_request_id)
                values (?, ?, 0, gen_random_uuid()) returning id
                """, Long.class, branchId, userId);
        var payment = payments.register(credit, 1, request);
        var replay = payments.register(credit, 1, request);

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_CASH_SESSION_REQUIRED);
        assertThat(balanceBeforeOpening).isEqualByComparingTo("5000.00");
        assertThat(payment.balanceAfter()).isEqualByComparingTo("4974.50");
        assertThat(replay).isEqualTo(payment);
        assertThat(jdbc.queryForList("select request_id from cash_movements where session_id = ?", UUID.class, cashSession))
                .containsExactly(payment.code());
        assertThat(jdbc.queryForObject("select amount from cash_movements where request_id = ?",
                BigDecimal.class, payment.code())).isEqualByComparingTo("25.50");
    }

    @Test
    void shouldRejectPaymentForAFutureInstallmentOrAnotherBranch() {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.PEN, TODAY.plusDays(1));
        var request = transfer("100.00");
        long otherBranch = createBranch();

        /* Act */

        var tooEarly = catchThrowableOfType(() -> payments.register(credit, 1, request), ConflictException.class);
        when(branches.getCurrentBranchId()).thenReturn(otherBranch);
        var unavailable = catchThrowableOfType(() -> payments.register(credit, 1, request), ResourceNotFoundException.class);

        /* Assert */

        assertThat(tooEarly.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_INSTALLMENT_NOT_DUE);
        assertThat(unavailable.getErrorCode()).isEqualTo(ErrorCode.CREDIT_NOT_FOUND);
    }

    @Test
    void shouldSerializeConcurrentPaymentsAgainstTheSameBalance() throws Exception {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.PEN, TODAY);
        var start = new CountDownLatch(1);

        try (var pool = Executors.newFixedThreadPool(2)) {

            /* Act */

            var first = pool.submit(() -> tryConcurrentPayment(credit, start));
            var second = pool.submit(() -> tryConcurrentPayment(credit, start));
            start.countDown();
            var firstResult = first.get(10, TimeUnit.SECONDS);
            var secondResult = second.get(10, TimeUnit.SECONDS);
            var balance = collections.list("", CollectionBand.ALL, 0, 20).items().getFirst().balance();

            /* Assert */

            assertThat(new String[]{firstResult, secondResult})
                    .containsExactlyInAnyOrder("APPLIED", ErrorCode.PAYMENT_EXCEEDS_BALANCE.name());
            assertThat(balance).isEqualByComparingTo("2000.00");
        }
    }

    @Test
    void shouldRejectChangedDetailsForAnAppliedRequest() {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.USD, TODAY);
        var request = transfer("100.00");
        payments.register(credit, 1, request);
        var changed = new RegisterPaymentRequest(request.requestId(), new BigDecimal("101.00"),
                request.method(), request.reference());

        /* Act */

        var failure = catchThrowableOfType(() -> payments.register(credit, 1, changed), ConflictException.class);
        var balance = collections.list("", CollectionBand.ALL, 0, 20).items().getFirst().balance();

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_REQUEST_CONFLICT);
        assertThat(balance).isEqualByComparingTo("4900.00");
    }

    @Test
    void shouldRejectDollarCashBeforeChangingTheBalance() {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.USD, TODAY);
        var request = new RegisterPaymentRequest(UUID.randomUUID(), new BigDecimal("25.50"), PaymentMethod.CASH, null);

        /* Act */

        var failure = catchThrowableOfType(() -> payments.register(credit, 1, request), ValidationException.class);
        var balance = collections.list("", CollectionBand.ALL, 0, 20).items().getFirst().balance();

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_METHOD_INVALID);
        assertThat(balance).isEqualByComparingTo("5000.00");
    }

    @Test
    void shouldApplyYapeInSolesAndStoreTheOperationNumberWithoutAnOpenCashSession() {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", FinancingCurrency.PEN, TODAY);
        var request = new RegisterPaymentRequest(UUID.randomUUID(), new BigDecimal("25.50"), PaymentMethod.YAPE, "123456");

        /* Act */

        var payment = payments.register(credit, 1, request);
        var stored = jdbc.queryForMap("select method, reference from payments where code = ?", payment.code());

        /* Assert */

        assertThat(payment.method()).isEqualTo(PaymentMethod.YAPE);
        assertThat(payment.balanceAfter()).isEqualByComparingTo("4974.50");
        assertThat(stored).containsEntry("method", "YAPE").containsEntry("reference", "123456");
    }

    @ParameterizedTest
    @CsvSource({"PEN,", "PEN,' '", "USD,123456"})
    void shouldRejectYapeWithoutAnOperationNumberOrForDollarInstallments(FinancingCurrency currency, String reference) {

        /* Arrange */

        var credit = createCredit("ROSA QUISPE", currency, TODAY);
        var request = new RegisterPaymentRequest(UUID.randomUUID(), new BigDecimal("25.50"), PaymentMethod.YAPE, reference);

        /* Act */

        var failure = catchThrowableOfType(() -> payments.register(credit, 1, request), ValidationException.class);
        var balance = collections.list("", CollectionBand.ALL, 0, 20).items().getFirst().balance();

        /* Assert */

        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_METHOD_INVALID);
        assertThat(balance).isEqualByComparingTo("5000.00");
    }

    private String tryConcurrentPayment(UUID credit, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            payments.register(credit, 1, transfer("3000.00"));
            return "APPLIED";
        } catch (ConflictException failure) {
            return failure.getErrorCode().name();
        }
    }

    private RegisterPaymentRequest transfer(String amount) {
        UUID operation = UUID.randomUUID();
        return new RegisterPaymentRequest(operation, new BigDecimal(amount), PaymentMethod.TRANSFER, operation.toString());
    }

    private long createBranch() {
        return jdbc.queryForObject("insert into branches(code, name, address) values (?, 'Sucursal', 'Calle de prueba') returning id",
                Long.class, UUID.randomUUID().toString().substring(0, 12));
    }

    private UUID createCredit(String name, FinancingCurrency currency, LocalDate dueDate) {
        long branch = branches.getCurrentBranchId();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long customer = jdbc.queryForObject("""
                insert into customers(customer_code, full_name, document_type, document_number, branch_id)
                values(gen_random_uuid(), ?, 'CE', ?, ?) returning id
                """, Long.class, name, suffix, branch);
        long vehicle = jdbc.queryForObject("""
                insert into vehicles(vehicle_code, vehicle_type, brand, model, manufacturing_year, color,
                                     chassis_number, engine_number, reference_price, branch_id, status)
                values(gen_random_uuid(), 'MOTO', 'MARCA', 'MODELO', 2025, 'ROJO', ?, ?, 6500, ?, 'RESERVED') returning id
                """, Long.class, "CH" + suffix, "EN" + suffix, branch);
        UUID applicationCode = UUID.randomUUID();
        jdbc.update("""
                insert into credit_applications(application_code, application_number, currency, vehicle_price,
                    down_payment, financed_amount, compensatory_interest_rate, installment_count,
                    customer_id, vehicle_id, branch_id, status, resolved_at, resolved_by)
                values(?, ?, ?, 6500, 1500, 5000, 0, 1, ?, ?, ?, 'APPROVED', now(), ?)
                """, applicationCode, "SOL-" + suffix, currency.name(), customer, vehicle, branch, userId);
        var request = new FormalizeCreditRequest(OffsetDateTime.parse("2026-10-15T15:00:00Z"), dueDate, true);
        return formalizations.formalize(applicationCode, request).creditCode();
    }

    /**
     * Incluye hoy y el septimo día, con saldo actualizado, sin incluir cuotas de otra sede.
     */
    @Test
    void shouldListOnlyUpcomingBalancesInTheLimaWindow() {

        /* Arrange */

        var partial = createCredit("HOY", FinancingCurrency.PEN, TODAY);
        var settled = createCredit("PAGADA", FinancingCurrency.PEN, TODAY);
        payments.register(partial, 1, transfer("25.50"));
        payments.register(settled, 1, transfer("5000.00"));
        createCredit("AYER", FinancingCurrency.PEN, TODAY.minusDays(1));
        createCredit("LIMITE", FinancingCurrency.USD, TODAY.plusDays(7));
        createCredit("POSTERIOR", FinancingCurrency.USD, TODAY.plusDays(8));
        long other = createBranch();
        when(branches.getCurrentBranchId()).thenReturn(other);
        createCredit("OTRA SEDE", FinancingCurrency.PEN, TODAY.plusDays(1));
        when(branches.getCurrentBranchId()).thenReturn(branchId);

        /* Act */

        var count = collections.upcoming(0, 0);
        var first = collections.upcoming(0, 1);
        var second = collections.upcoming(1, 1);
        var empty = collections.upcoming(Integer.MAX_VALUE, 50);

        /* Assert */

        assertThat(count.date()).isEqualTo(TODAY);
        assertThat(count.totalElements()).isEqualTo(2);
        assertThat(count.items()).isEmpty();
        assertThat(first.items()).singleElement().satisfies(item -> {
            assertThat(item.customerName()).isEqualTo("HOY");
            assertThat(item.balance()).isEqualByComparingTo("4974.50");
        });
        assertThat(second.items()).singleElement().satisfies(item -> {
            assertThat(item.dueDate()).isEqualTo(TODAY.plusDays(7));
            assertThat(item.currency()).isEqualTo(FinancingCurrency.USD);
        });
        assertThat(empty.items()).isEmpty();
    }
}
