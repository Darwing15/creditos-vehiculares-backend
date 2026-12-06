package pe.sotomayor.creditos.credit.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import pe.sotomayor.creditos.credit.application.dto.schedulepreview.FormalizeCreditRequest;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.FormalizeCreditUseCase;
import pe.sotomayor.creditos.credit.domain.service.installment.InstallmentScheduleGenerator;

import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "spring.security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Import(PostgresTestContainer.class)
class FormalizeCreditPersistenceTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private FormalizeCreditUseCase useCase;
    @MockitoBean
    private CurrentBranchProvider branchProvider;
    @MockitoSpyBean
    private InstallmentScheduleGenerator scheduleGenerator;
    private UUID code;
    private long applicationId;
    private long vehicleId;

    @BeforeEach
    void seed() {
        long branch = jdbc.queryForObject("select id from branches where code='CENT'", Long.class);
        long user = jdbc.queryForObject("select id from users where email='admin@example.invalid'", Long.class);
        when(branchProvider.getCurrentBranchId()).thenReturn(branch);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long customer = jdbc.queryForObject("""
                insert into customers(customer_code,full_name,document_type,document_number,branch_id,is_active)
                values(gen_random_uuid(),'CLIENTE','CE',?,?,true) returning id
                """, Long.class, suffix, branch);
        vehicleId = jdbc.queryForObject("""
                insert into vehicles(vehicle_code,vehicle_type,brand,model,manufacturing_year,color,chassis_number,engine_number,reference_price,branch_id,status)
                values(gen_random_uuid(),'MOTO','MARCA','MODELO',2025,'ROJO',?,?,6500,?,'RESERVED') returning id
                """, Long.class, "CH" + suffix, "EN" + suffix, branch);
        code = UUID.randomUUID();
        applicationId = jdbc.queryForObject("""
                insert into credit_applications(application_code,application_number,currency,vehicle_price,down_payment,financed_amount,
                compensatory_interest_rate,installment_count,customer_id,vehicle_id,branch_id,status,resolved_at,resolved_by)
                values(?,?,'PEN',6500,1500,5000,1.80,6,?,?,?,'APPROVED',now(),?) returning id
                """, Long.class, code, "SOL-" + suffix, customer, vehicleId, branch, user);
    }

    @Test
    void shouldPersistCreditAndScheduleWhenApprovedApplicationIsFormalized() {

        /* Arrange */

        var request = createRequest();

        /* Act */

        var result = useCase.formalize(code, request);
        var loaded = useCase.get(code);

        /* Assert */

        assertThat(result.creditNumber()).isEqualTo(loaded.creditNumber());
        assertThat(loaded.installments()).hasSize(6);
        assertThat(loaded.installments().getLast().amount()).isEqualByComparingTo("920.00");
        assertThat(loaded.installments().getFirst().dueDate()).isEqualTo(LocalDate.of(2025, 2, 15));
        assertThat(jdbc.queryForObject("select status::text from vehicles where id=?", String.class, vehicleId))
                .isEqualTo("SOLD");
        assertThat(jdbc.queryForObject("select count(*) from credits where credit_application_id=?", Integer.class, applicationId))
                .isEqualTo(1);
        assertThatThrownBy(() -> useCase.formalize(code, request)).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRollbackCreditAndVehicleWhenScheduleGenerationFails() {

        /* Arrange */

        doThrow(new IllegalStateException("failure after credit insert"))
                .when(scheduleGenerator)
                .generate(any(), anyInt(), any(), anyList(), anyLong());

        /* Act and Assert */

        assertThatThrownBy(() -> useCase.formalize(code, createRequest()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("select count(*) from credits where credit_application_id=?", Integer.class, applicationId))
                .isZero();
        assertThat(jdbc.queryForObject("select status::text from vehicles where id=?", String.class, vehicleId))
                .isEqualTo("RESERVED");
    }

    @Test
    void shouldCreateOnlyOneCreditWhenFormalizationsRace() throws Exception {

        /* Arrange */

        var executor = Executors.newFixedThreadPool(2);
        try {
            /* Act */

            var tasks = List.of(executor.submit(() -> attempt()), executor.submit(() -> attempt()));
            var outcomes = List.of(tasks.get(0).get(), tasks.get(1).get());

            /* Assert */

            assertThat(outcomes).containsExactlyInAnyOrder("created", "conflict");
            assertThat(jdbc.queryForObject("select count(*) from credits where credit_application_id=?", Integer.class, applicationId))
                    .isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldRejectSundayWhenFirstDueDateIsNotBusinessDay() {

        /* Arrange */

        var request = new FormalizeCreditRequest(
                OffsetDateTime.parse("2025-01-15T15:00:00Z"),
                LocalDate.of(2025, 2, 16),
                true);

        /* Act and Assert */

        assertThatThrownBy(() -> useCase.formalize(code, request))
                .isInstanceOf(ValidationException.class);
        assertThat(jdbc.queryForObject("select count(*) from credits where credit_application_id=?", Integer.class, applicationId))
                .isZero();
    }

    @Test
    void shouldHideApplicationWhenItBelongsToAnotherBranch() {

        /* Arrange */

        long other = jdbc.queryForObject("select id from branches where code='TINGO'", Long.class);
        when(branchProvider.getCurrentBranchId()).thenReturn(other);

        /* Act and Assert */

        assertThatThrownBy(() -> useCase.formalize(code, createRequest()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.get(code)).isInstanceOf(ResourceNotFoundException.class);
    }

    private String attempt() {
        try {
            useCase.formalize(code, createRequest());
            return "created";
        } catch (ConflictException expected) {
            return "conflict";
        }
    }

    private FormalizeCreditRequest createRequest() {
        return new FormalizeCreditRequest(
                OffsetDateTime.parse("2025-01-15T15:00:00Z"),
                LocalDate.of(2025, 2, 15),
                true);
    }
}
