package pe.sotomayor.creditos.security.application.service.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import pe.sotomayor.creditos.security.application.dto.auth.request.ResetPasswordRequest;
import pe.sotomayor.creditos.security.domain.model.entity.Branch;
import pe.sotomayor.creditos.security.domain.model.entity.Role;
import pe.sotomayor.creditos.security.domain.model.entity.User;
import pe.sotomayor.creditos.security.domain.repository.UserRepository;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.PasswordReuseException;
import pe.sotomayor.creditos.shared.exception.ValidationException;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T17:00:00Z");
    private static final String EMAIL = "operador@example.test";
    private static final String TOKEN = "a".repeat(43);
    private static final String NEW_PASSWORD = "una contraseña nueva";

    @Mock
    private UserRepository users;

    @Mock
    private PasswordEncoder encoder;

    @Mock
    private Clock clock;

    @InjectMocks
    private PasswordResetService service;

    @Test
    void shouldStoreOnlyTheHashWhenAnEnabledAccountRequestsAReset() {
        /* Arrange */
        User user = account();
        when(clock.instant()).thenReturn(NOW);
        when(users.findForAuthenticationByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        /* Act */
        var delivery = service.issue(EMAIL).orElseThrow();
        var duplicate = service.issue(EMAIL);

        /* Assert */
        assertThat(delivery.email()).isEqualTo(EMAIL);
        assertThat(delivery.token()).matches("[A-Za-z0-9_-]{43}");
        assertThat(user.getPasswordResetTokenHash()).matches("[a-f0-9]{64}")
                .isNotEqualTo(delivery.token());
        assertThat(user.getPasswordResetExpiresAt())
                .isEqualTo(NOW.plusSeconds(900));
        assertThat(user.getPasswordResetTokenVersion())
                .isEqualTo(user.getTokenVersion());
        assertThat(duplicate).isEmpty();
        verify(users).saveAndFlush(user);
        verifyNoInteractions(encoder);
    }

    @Test
    void shouldSkipDeliveryWhenTheAccountIsInactiveOrUnknown() {
        /* Arrange */
        User inactive = account();
        inactive.setActive(false);
        when(clock.instant()).thenReturn(NOW);
        when(users.findForAuthenticationByEmail(EMAIL))
                .thenReturn(Optional.of(inactive));

        /* Act */
        var disabled = service.issue(EMAIL);
        var unknown = service.issue("unknown@example.test");

        /* Assert */
        assertThat(disabled).isEmpty();
        assertThat(unknown).isEmpty();
        verify(users, never()).saveAndFlush(inactive);
        verifyNoInteractions(encoder);
    }

    @Test
    void shouldAllowAnotherEmailWhenTheCooldownElapses() {
        /* Arrange */
        User user = account();
        when(clock.instant()).thenReturn(NOW, NOW.plusSeconds(120));
        when(users.findForAuthenticationByEmail(EMAIL))
                .thenReturn(Optional.of(user));
        var first = service.issue(EMAIL).orElseThrow();
        String previousHash = user.getPasswordResetTokenHash();

        /* Act */
        var next = service.issue(EMAIL).orElseThrow();

        /* Assert */
        assertThat(next.token()).isNotEqualTo(first.token());
        assertThat(user.getPasswordResetTokenHash())
                .isNotEqualTo(previousHash);
        assertThat(user.getPasswordResetExpiresAt())
                .isEqualTo(NOW.plusSeconds(1020));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldRejectTheResetWhenTheTokenExpiredOrTheSessionVersionChanged(boolean expired) {
        /* Arrange */
        User user = account();
        user.setPasswordResetExpiresAt(expired ? NOW : NOW.plusSeconds(1));
        user.setPasswordResetTokenVersion(expired ? 1L : 0L);
        when(clock.instant()).thenReturn(NOW);
        when(users.findByPasswordResetTokenHash(anyString()))
                .thenReturn(Optional.of(user));

        /* Act */
        Throwable thrown = catchThrowable(() -> service.reset(new ResetPasswordRequest(TOKEN, NEW_PASSWORD)));

        /* Assert */
        assertThat(thrown).isInstanceOf(ValidationException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        verify(users, never()).saveAndFlush(user);
        verifyNoInteractions(encoder);
    }

    @Test
    void shouldKeepTheLinkWhenTheRequestedPasswordMatchesTheCurrentPassword() {
        /* Arrange */
        User user = account();
        user.setPasswordResetTokenHash("saved-hash");
        user.setPasswordResetExpiresAt(NOW.plusSeconds(1));
        user.setPasswordResetTokenVersion(1L);
        when(clock.instant()).thenReturn(NOW);
        when(users.findByPasswordResetTokenHash(anyString()))
                .thenReturn(Optional.of(user));
        when(encoder.matches(NEW_PASSWORD, user.getPassword()))
                .thenReturn(true);

        /* Act */
        Throwable thrown = catchThrowable(() -> service.reset(new ResetPasswordRequest(TOKEN, NEW_PASSWORD)));

        /* Assert */
        assertThat(thrown).isInstanceOf(PasswordReuseException.class);
        assertThat(user.getPasswordResetTokenHash())
                .isEqualTo("saved-hash");
        assertThat(user.getTokenVersion()).isEqualTo(1L);
        verify(users, never()).saveAndFlush(user);
    }

    private User account() {
        return User.builder()
                .email(EMAIL)
                .password("hashed")
                .role(Role.builder().build())
                .branch(Branch.builder().build())
                .build();
    }
}
