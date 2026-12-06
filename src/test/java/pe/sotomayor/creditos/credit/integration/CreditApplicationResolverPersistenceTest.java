package pe.sotomayor.creditos.credit.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import pe.sotomayor.creditos.credit.application.mapper.creditapplication.CreditApplicationMapperImpl;
import pe.sotomayor.creditos.credit.application.service.creditapplication.GetCreditApplicationResolverService;
import pe.sotomayor.creditos.credit.application.service.creditapplication.GetCreditApplicationService;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationResolverUseCase;

import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.security.CurrentBranchProvider;
import pe.sotomayor.creditos.support.PostgresTestContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.Mockito.when;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostgresTestContainer.class, GetCreditApplicationService.class, GetCreditApplicationResolverService.class,
        CreditApplicationMapperImpl.class, CreditApplicationResolverPersistenceTest.MethodSecurity.class})
class CreditApplicationResolverPersistenceTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurity {
    }

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private GetCreditApplicationResolverUseCase service;
    @MockitoBean
    private CurrentBranchProvider branchProvider;
    private UUID code;
    private long resolverId;
    private long otherBranch;

    @BeforeEach
    void seed() {
        long branch = jdbc.queryForObject("select id from branches where code='CENT'", Long.class);
        otherBranch = jdbc.queryForObject("select id from branches where code='TINGO'", Long.class);
        resolverId = jdbc.queryForObject("select id from users where email='admin@example.invalid'", Long.class);
        when(branchProvider.getCurrentBranchId()).thenReturn(branch);
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long customer = jdbc.queryForObject("""
                insert into customers(customer_code,full_name,document_type,document_number,branch_id,is_active)
                values(gen_random_uuid(),'CLIENTE','CE',?,?,true) returning id
                """, Long.class, suffix, branch);
        long vehicle = jdbc.queryForObject("""
                insert into vehicles(vehicle_code,vehicle_type,brand,model,manufacturing_year,color,chassis_number,engine_number,reference_price,branch_id,status)
                values(gen_random_uuid(),'MOTO','MARCA','MODELO',2025,'ROJO',?,?,6500,?,'RESERVED') returning id
                """, Long.class, "CH" + suffix, "EN" + suffix, branch);
        code = UUID.randomUUID();
        jdbc.update("""
                insert into credit_applications(application_code,application_number,currency,vehicle_price,down_payment,financed_amount,
                compensatory_interest_rate,installment_count,customer_id,vehicle_id,branch_id,status,resolved_at,resolved_by)
                values(?,?,'PEN',6500,1500,5000,1.80,6,?,?,?,'APPROVED',now(),?)
                """, code, "SOL-" + suffix, customer, vehicle, branch, resolverId);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldReturnInactiveResolverNameWhenApplicationIsVisible() {

        /* Arrange */

        jdbc.update("update users set full_name='ANA PEREZ', is_active=false where id=?", resolverId);

        /* Act */

        var result = service.getResolver(code);

        /* Assert */

        assertThat(result.resolvedBy()).isEqualTo(resolverId);
        assertThat(result.name()).isEqualTo("ANA PEREZ");
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldReturnOnlyIdentifierWhenResolverIsDeleted() {

        /* Arrange */

        jdbc.update("update users set is_deleted=true, deleted_at=now() where id=?", resolverId);

        /* Act */

        var result = service.getResolver(code);

        /* Assert */

        assertThat(result.resolvedBy()).isEqualTo(resolverId);
        assertThat(result.name()).isNull();
    }

    @Test
    @WithMockUser(authorities = "credit-applications:read")
    void shouldHideResolverWhenApplicationBelongsToAnotherBranch() {

        /* Arrange */

        when(branchProvider.getCurrentBranchId())
                .thenReturn(otherBranch);

        /* Act and Assert */

        assertThatThrownBy(() -> service.getResolver(code))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @WithMockUser(authorities = "credit-applications:resolve")
    void shouldRejectLookupWhenUserLacksReadAuthority() {

        /* Act and Assert */

        assertThatThrownBy(() -> service.getResolver(code))
                .isInstanceOf(AccessDeniedException.class);
    }
}
