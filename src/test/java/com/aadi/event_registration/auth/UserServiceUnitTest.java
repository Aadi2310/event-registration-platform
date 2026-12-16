package com.aadi.event_registration.auth;

import com.aadi.event_registration.auth.dto.request.LoginRequest;
import com.aadi.event_registration.auth.dto.request.RegisterRequest;
import com.aadi.event_registration.auth.dto.request.ResetPasswordRequest;
import com.aadi.event_registration.auth.entity.RefreshToken;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.RefreshTokenRepository;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.auth.service.*;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UserServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void registrationNormalizesFieldsAndQueuesVerificationEmail() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        TokenStore tokens = mock(TokenStore.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        when(encoder.encode(anyString())).thenReturn("hash");
        when(users.existsByEmail("person@example.test")).thenReturn(false);
        when(users.saveAndFlush(any())).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });
        UserService service = service(users, mock(RefreshTokenRepository.class), encoder, tokens,
                mock(LoginRateLimiter.class), mock(JwtService.class), events);

        var result = service.register(new RegisterRequest(" Person ", " PERSON@EXAMPLE.TEST ",
                "Strongpass1", Role.ATTENDEE));

        assertEquals("person@example.test", result.email());
        assertEquals("Person", result.name());
        assertEquals(CLOCK.instant(), usersSaved(users).getCreatedAt());
        verify(tokens).store(eq("verify"), anyString(), eq(7L), eq(Duration.ofMinutes(15)));
        verify(events).publishEvent(argThat((Object event) -> event instanceof AuthEmailEvent mail
                && mail.recipient().equals("person@example.test") && mail.template().equals("verify-email.html")));
    }

    @Test
    void registrationRejectsAdminRoleDuplicateEmailAndDatabaseRace() {
        UserRepository users = mock(UserRepository.class);
        UserService service = service(users, mock(RefreshTokenRepository.class), mock(PasswordEncoder.class),
                mock(TokenStore.class), mock(LoginRateLimiter.class), mock(JwtService.class), mock(ApplicationEventPublisher.class));
        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class, () -> service.register(
                new RegisterRequest("A", "a@example.test", "Strongpass1", Role.ADMIN))).getCode());

        when(users.existsByEmail("a@example.test")).thenReturn(true);
        assertEquals("EMAIL_ALREADY_USED", assertThrows(ApiException.class, () -> service.register(
                new RegisterRequest("A", "a@example.test", "Strongpass1", Role.ATTENDEE))).getCode());

        when(users.existsByEmail("a@example.test")).thenReturn(false);
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertEquals("EMAIL_ALREADY_USED", assertThrows(ApiException.class, () -> service.register(
                new RegisterRequest("A", "a@example.test", "Strongpass1", Role.ATTENDEE))).getCode());
    }

    @Test
    void loginReturnsTokensForVerifiedActiveUser() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        JwtService jwt = mock(JwtService.class);
        RefreshTokenRepository refresh = mock(RefreshTokenRepository.class);
        LoginRateLimiter rateLimiter = mock(LoginRateLimiter.class);
        User user = user(true, true);
        when(users.findByEmail("person@example.test")).thenReturn(Optional.of(user));
        when(encoder.matches("Strongpass1", "password-hash")).thenReturn(true);
        when(jwt.generateToken(user)).thenReturn("access");
        when(rateLimiter.key(anyString(), anyString())).thenAnswer(invocation -> "login:"
                + invocation.getArgument(0) + ":" + invocation.getArgument(1));
        UserService service = service(users, refresh, encoder, mock(TokenStore.class), rateLimiter,
                jwt, mock(ApplicationEventPublisher.class));

        var result = service.login(new LoginRequest(" PERSON@EXAMPLE.TEST ", "Strongpass1"), "127.0.0.1");

        assertEquals("access", result.accessToken());
        assertEquals("Bearer", result.tokenType());
        assertEquals(900, result.expiresIn());
        verify(rateLimiter).success("login:person@example.test:127.0.0.1");
        verify(refresh).save(argThat(token -> token.getUser() == user
                && token.getTokenHash() != null && token.getFamilyId() != null
                && token.getExpiresAt().equals(CLOCK.instant().plus(Duration.ofDays(7)))));
    }

    @Test
    void loginRejectsWrongPasswordBannedUnverifiedAndDisabledUsers() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        LoginRateLimiter limiter = mock(LoginRateLimiter.class);
        when(limiter.key(anyString(), anyString())).thenAnswer(invocation -> "login:"
                + invocation.getArgument(0) + ":" + invocation.getArgument(1));
        UserService service = service(users, mock(RefreshTokenRepository.class), encoder, mock(TokenStore.class),
                limiter, mock(JwtService.class), mock(ApplicationEventPublisher.class));
        when(users.findByEmail("person@example.test")).thenReturn(Optional.empty());
        ApiException missing = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("person@example.test", "bad"), null));
        assertEquals("INVALID_CREDENTIALS", missing.getCode());
        verify(encoder).matches(eq("bad"), anyString());
        verify(limiter).failure("login:person@example.test:unknown");

        User banned = user(true, true);
        banned.setBannedAt(CLOCK.instant().minusSeconds(2));
        when(users.findByEmail("person@example.test")).thenReturn(Optional.of(banned));
        when(encoder.matches(anyString(), anyString())).thenReturn(true);
        assertEquals("ACCOUNT_BANNED", assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("person@example.test", "x"), null)).getCode());

        User unverified = user(false, true);
        when(users.findByEmail("person@example.test")).thenReturn(Optional.of(unverified));
        assertEquals("EMAIL_NOT_VERIFIED", assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("person@example.test", "x"), null)).getCode());

        User disabled = user(true, false);
        when(users.findByEmail("person@example.test")).thenReturn(Optional.of(disabled));
        assertEquals("ACCOUNT_DISABLED", assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("person@example.test", "x"), null)).getCode());
    }

    @Test
    void refreshRotatesTokenWithinTheExistingFamily() {
        RefreshTokenRepository refresh = mock(RefreshTokenRepository.class);
        JwtService jwt = mock(JwtService.class);
        User user = user(true, true);
        RefreshToken prior = refresh("raw-token", "family", user, CLOCK.instant().plusSeconds(60));
        when(refresh.findByTokenHashForUpdate(TokenHashing.sha256("raw-token"))).thenReturn(Optional.of(prior));
        when(refresh.revokeIfActive(prior.getId(), CLOCK.instant())).thenReturn(1);
        when(jwt.generateToken(user)).thenReturn("access");
        UserService service = service(mock(UserRepository.class), refresh, mock(PasswordEncoder.class),
                mock(TokenStore.class), mock(LoginRateLimiter.class), jwt, mock(ApplicationEventPublisher.class));

        var result = service.refresh("raw-token");

        assertEquals("access", result.accessToken());
        verify(refresh).save(argThat(next -> next.getFamilyId().equals("family")
                && !next.getTokenHash().equals(prior.getTokenHash())));
    }

    @Test
    void expiredRefreshIsInvalidAndLogoutRevokesItsFamily() {
        RefreshTokenRepository refresh = mock(RefreshTokenRepository.class);
        RefreshToken expired = refresh("old", "family-2", user(true, true), CLOCK.instant());
        when(refresh.findByTokenHashForUpdate(TokenHashing.sha256("old"))).thenReturn(Optional.of(expired));
        UserService service = service(mock(UserRepository.class), refresh, mock(PasswordEncoder.class),
                mock(TokenStore.class), mock(LoginRateLimiter.class), mock(JwtService.class), mock(ApplicationEventPublisher.class));
        assertEquals("REFRESH_TOKEN_INVALID", assertThrows(ApiException.class, () -> service.refresh("old")).getCode());

        when(refresh.findByTokenHash(TokenHashing.sha256("logout"))).thenReturn(Optional.of(expired));
        service.logout("logout");
        verify(refresh).revokeFamily("family-2", CLOCK.instant());
    }

    @Test
    void verifyEmailIsSingleUseAndProfileLookupReturnsNotFound() {
        UserRepository users = mock(UserRepository.class);
        TokenStore tokens = mock(TokenStore.class);
        User user = user(false, true);
        when(tokens.consume("verify", "valid")).thenReturn(7L, null);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        UserService service = service(users, mock(RefreshTokenRepository.class), mock(PasswordEncoder.class),
                tokens, mock(LoginRateLimiter.class), mock(JwtService.class), mock(ApplicationEventPublisher.class));
        service.verifyEmail("valid");
        assertTrue(user.isVerified());
        verify(users).save(user);
        assertEquals("INVALID_TOKEN", assertThrows(ApiException.class, () -> service.verifyEmail("valid")).getCode());
        when(users.findById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.getProfile(9L)).getStatus());
    }

    @Test
    void resendAndForgotPasswordRespectEligibilityAndRedisFailures() {
        UserRepository users = mock(UserRepository.class);
        TokenStore tokens = mock(TokenStore.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        User unverified = user(false, true);
        User verified = user(true, true);
        when(users.findByEmail("person@example.test")).thenReturn(Optional.of(unverified), Optional.of(verified));
        when(tokens.incrementCounter(anyString(), eq(Duration.ofHours(1)))).thenReturn(1L, 4L);
        UserService service = service(users, mock(RefreshTokenRepository.class), mock(PasswordEncoder.class),
                tokens, mock(LoginRateLimiter.class), mock(JwtService.class), events);
        service.resendVerification(" PERSON@EXAMPLE.TEST ");
        verify(tokens).store(eq("verify"), anyString(), eq(7L), eq(Duration.ofMinutes(15)));
        service.forgotPassword("person@example.test");
        verify(events, times(1)).publishEvent(any(AuthEmailEvent.class));

        when(tokens.incrementCounter(anyString(), eq(Duration.ofHours(1)))).thenThrow(new IllegalStateException("redis"));
        ApiException unavailable = assertThrows(ApiException.class, () -> service.resendVerification("person@example.test"));
        assertEquals("TOKEN_STORE_UNAVAILABLE", unavailable.getCode());
    }

    @Test
    void resetPasswordUpdatesHashAndRevokesRefreshTokens() {
        UserRepository users = mock(UserRepository.class);
        RefreshTokenRepository refresh = mock(RefreshTokenRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        TokenStore tokens = mock(TokenStore.class);
        User user = user(false, true);
        when(tokens.consume("pwreset", "reset-token")).thenReturn(7L);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        UserService service = service(users, refresh, encoder, tokens, mock(LoginRateLimiter.class),
                mock(JwtService.class), mock(ApplicationEventPublisher.class));
        when(encoder.encode("Strongpass2")).thenReturn("new-hash");

        service.resetPassword(new ResetPasswordRequest("reset-token", "Strongpass2"));

        assertEquals("new-hash", user.getPassword());
        assertTrue(user.isVerified());
        verify(refresh).revokeAllForUser(7L, CLOCK.instant());
    }

    private static User usersSaved(UserRepository users) {
        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    private static User user(boolean verified, boolean active) {
        return User.builder().id(7L).name("Person").email("person@example.test").password("password-hash")
                .role(Role.ATTENDEE).isVerified(verified).isActive(active).createdAt(CLOCK.instant()).build();
    }

    private static RefreshToken refresh(String raw, String family, User user, Instant expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setId(11L); token.setUser(user); token.setTokenHash(TokenHashing.sha256(raw));
        token.setFamilyId(family); token.setCreatedAt(CLOCK.instant()); token.setExpiresAt(expiresAt);
        return token;
    }

    private static UserService service(UserRepository users, RefreshTokenRepository refresh, PasswordEncoder encoder,
            TokenStore tokens, LoginRateLimiter limiter, JwtService jwt, ApplicationEventPublisher events) {
        when(encoder.encode(anyString())).thenReturn("password-hash");
        return new UserService(users, refresh, encoder, jwt, tokens, limiter, properties(), CLOCK, events);
    }

    private static AppProperties properties() {
        return new AppProperties("http://localhost:8080",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5))),
                new AppProperties.Admin("", ""), List.of());
    }
}
