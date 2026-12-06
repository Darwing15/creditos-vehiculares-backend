package pe.sotomayor.creditos.credit.application.service.creditapplication;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.sotomayor.creditos.credit.application.dto.creditapplication.response.CreditApplicationResponse;
import pe.sotomayor.creditos.credit.application.usecase.creditapplication.GetCreditApplicationUseCase;
import pe.sotomayor.creditos.credit.domain.model.enumeration.CreditApplicationStatus;
import pe.sotomayor.creditos.credit.domain.model.enumeration.FinancingCurrency;
import pe.sotomayor.creditos.security.domain.repository.UserRepository;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetCreditApplicationResolverServiceTest {
    @Mock private GetCreditApplicationUseCase applications;
    @Mock private UserRepository users;
    @InjectMocks private GetCreditApplicationResolverService service;

    @Test
    void shouldReturnCurrentNameWhenResolverExists() {
        /* Arrange */
        UUID code = createCode();
        when(applications.getByApplicationCode(code)).thenReturn(createApplication(42L));
        when(users.findVisibleNameById(42L)).thenReturn(Optional.of("ANA PEREZ"));
        /* Act */
        var result = service.getResolver(code);
        /* Assert */
        assertThat(result.resolvedBy()).isEqualTo(42L);
        assertThat(result.name()).isEqualTo("ANA PEREZ");
        verify(applications).getByApplicationCode(code);
        verify(users).findVisibleNameById(42L);
        verifyNoMoreInteractions(applications, users);
    }

    @Test
    void shouldReturnIdentifierWithoutNameWhenUserIsUnavailable() {
        /* Arrange */
        UUID code = createCode();
        when(applications.getByApplicationCode(code)).thenReturn(createApplication(42L));
        when(users.findVisibleNameById(42L)).thenReturn(Optional.empty());
        /* Act */
        var result = service.getResolver(code);
        /* Assert */
        assertThat(result.resolvedBy()).isEqualTo(42L);
        assertThat(result.name()).isNull();
        verify(applications).getByApplicationCode(code);
        verify(users).findVisibleNameById(42L);
        verifyNoMoreInteractions(applications, users);
    }

    @Test
    void shouldSkipUserLookupWhenApplicationHasNoResolver() {
        /* Arrange */
        UUID code = createCode();
        when(applications.getByApplicationCode(code)).thenReturn(createApplication(null));
        /* Act */
        var result = service.getResolver(code);
        /* Assert */
        assertThat(result.resolvedBy()).isNull();
        assertThat(result.name()).isNull();
        verify(applications).getByApplicationCode(code);
        verifyNoMoreInteractions(applications);
        verifyNoInteractions(users);
    }

    @Test
    void shouldNotQueryUserWhenApplicationIsNotVisible() {
        /* Arrange */
        UUID code = createCode();
        when(applications.getByApplicationCode(code)).thenThrow(new ResourceNotFoundException(
                ErrorCode.CREDIT_APPLICATION_NOT_FOUND, "Not found"));
        /* Act and Assert */
        assertThatThrownBy(() -> service.getResolver(code)).isInstanceOf(ResourceNotFoundException.class);
        verify(applications).getByApplicationCode(code);
        verifyNoMoreInteractions(applications);
        verifyNoInteractions(users);
    }

    private UUID createCode() { return UUID.fromString("550e8400-e29b-41d4-a716-446655440001"); }
    private CreditApplicationResponse createApplication(Long resolvedBy) {
        return new CreditApplicationResponse(createCode(), "SOL-01", 1L, 2L, 3L, FinancingCurrency.PEN,
                new BigDecimal("6500.00"), new BigDecimal("1500.00"), new BigDecimal("5000.00"),
                new BigDecimal("1.80"), 6, CreditApplicationStatus.APPROVED,
                OffsetDateTime.parse("2026-11-16T12:00:00Z"), resolvedBy, null);
    }
}
