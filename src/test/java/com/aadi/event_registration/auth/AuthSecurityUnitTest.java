package com.aadi.event_registration.auth;

import com.aadi.event_registration.auth.dto.request.ResetPasswordRequest;
import com.aadi.event_registration.auth.entity.RefreshToken;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.RefreshTokenRepository;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.auth.service.*;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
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

class AuthSecurityUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void tokenConsumptionIsSingleUseAndHashesRedisKey() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.getAndDelete(anyString())).thenReturn("23", null);
        TokenStore store = new TokenStore(redis);

        assertEquals(23L, store.consume("verify", "one-time-value"));
        assertNull(store.consume("verify", "one-time-value"));
        verify(values, times(2)).getAndDelete("auth:verify:" + TokenHashing.sha256("one-time-value"));
    }

    @Test
    void refreshTokenReplayRevokesItsFamily() {
        UserRepository users = mock(UserRepository.class);
        RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("dummy-hash");
        RefreshToken replayed = new RefreshToken();
        replayed.setId(8L);
        replayed.setFamilyId("family-1");
        replayed.setTokenHash(TokenHashing.sha256("replayed"));
        replayed.setRevokedAt(Instant.parse("2025-12-31T23:00:00Z"));
        when(refreshTokens.findByTokenHashForUpdate(replayed.getTokenHash())).thenReturn(Optional.of(replayed));
        UserService service = service(users, refreshTokens, encoder, mock(TokenStore.class));

        ApiException error = assertThrows(ApiException.class, () -> service.refresh("replayed"));
        assertEquals("REFRESH_TOKEN_REUSED", error.getCode());
        verify(refreshTokens).revokeFamily("family-1", CLOCK.instant());
    }

    @Test
    void resetTokenReuseIsRejectedBeforeChangingAccount() {
        UserRepository users = mock(UserRepository.class);
        RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("dummy-hash");
        TokenStore tokens = mock(TokenStore.class);
        when(tokens.consume("pwreset", "used-token")).thenReturn(null);
        UserService service = service(users, refreshTokens, encoder, tokens);

        ApiException error = assertThrows(ApiException.class,
                () -> service.resetPassword(new ResetPasswordRequest("used-token", "Strongpass1")));
        assertEquals("INVALID_TOKEN", error.getCode());
        verifyNoInteractions(users, refreshTokens);
    }

    @Test
    void passwordResetMarksUserVerifiedAndRevokesRefreshTokens() {
        UserRepository users = mock(UserRepository.class);
        RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("encoded-password");
        TokenStore tokens = mock(TokenStore.class);
        when(tokens.consume("pwreset", "valid-token")).thenReturn(42L);
        User user = User.builder().id(42L).email("person@example.test").isVerified(false).isActive(true).build();
        when(users.findById(42L)).thenReturn(Optional.of(user));
        UserService service = service(users, refreshTokens, encoder, tokens);

        service.resetPassword(new ResetPasswordRequest("valid-token", "Strongpass1"));

        assertTrue(user.isVerified());
        assertEquals("encoded-password", user.getPassword());
        verify(refreshTokens).revokeAllForUser(42L, CLOCK.instant());
    }

    @Test
    void fifthFailedLoginIsRateLimitedAndFurtherAttemptsStayLocked() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment("login-key")).thenReturn(1L, 2L, 3L, 4L, 5L);
        AppProperties properties = properties();
        LoginRateLimiter limiter = new LoginRateLimiter(redis, properties);

        for (int i = 0; i < 4; i++) limiter.failure("login-key");
        ApiException fifth = assertThrows(ApiException.class, () -> limiter.failure("login-key"));
        assertEquals("RATE_LIMITED", fifth.getCode());
        when(values.get("login-key")).thenReturn("5");
        ApiException locked = assertThrows(ApiException.class, () -> limiter.rejectIfLocked("login-key"));
        assertEquals(429, locked.getStatus().value());
    }

    private UserService service(UserRepository users, RefreshTokenRepository refreshTokens,
                                PasswordEncoder encoder, TokenStore tokenStore) {
        return new UserService(users, refreshTokens, encoder, mock(JwtService.class), tokenStore,
                mock(LoginRateLimiter.class), properties(), CLOCK, mock(org.springframework.context.ApplicationEventPublisher.class));
    }

    private static AppProperties properties() {
        return new AppProperties("http://localhost:8080",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)),
                new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5, 15, 60, 240))),
                new AppProperties.Admin("", ""), List.of());
    }
}
