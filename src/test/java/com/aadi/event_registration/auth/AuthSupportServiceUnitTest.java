package com.aadi.event_registration.auth;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.auth.service.AdminBootstrap;
import com.aadi.event_registration.auth.service.JwtService;
import com.aadi.event_registration.auth.service.LoginRateLimiter;
import com.aadi.event_registration.auth.service.TokenHashing;
import com.aadi.event_registration.auth.service.TokenStore;
import com.aadi.event_registration.common.enums.Role;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthSupportServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void jwtRoundTripExposesIdentityClaimsAndRejectsInvalidTokens() {
        JwtService jwt = new JwtService(properties(), CLOCK);
        User user = User.builder().id(81L).email("person@example.test").role(Role.ORGANISER).build();
        String token = jwt.generateToken(user);

        assertTrue(jwt.isTokenValid(token));
        assertEquals(81L, jwt.extractId(token));
        assertEquals("ORGANISER", jwt.extractRole(token));
        assertEquals("person@example.test", jwt.extractEmail(token));
        assertFalse(jwt.isTokenValid("malformed"));
    }

    @Test
    void bootstrapCreatesAdminOnlyWhenConfiguredAndNoAdminExists() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);
        when(encoder.encode("Strongpass1")).thenReturn("encoded");
        AdminBootstrap bootstrap = new AdminBootstrap(users, encoder, properties(" ADMIN@EXAMPLE.TEST ", "Strongpass1"), CLOCK);
        bootstrap.run();
        verify(users).save(argThat(admin -> admin.getRole() == Role.ADMIN && admin.isVerified() && admin.isActive()
                && admin.getEmail().equals("admin@example.test") && admin.getCreatedAt().equals(CLOCK.instant())));

        when(users.existsByRole(Role.ADMIN)).thenReturn(true);
        new AdminBootstrap(users, encoder, properties("admin@example.test", "Strongpass1"), CLOCK).run();
        new AdminBootstrap(users, encoder, properties("", ""), CLOCK).run();
        verify(users, times(1)).save(any());
    }

    @Test
    void tokenStoreHashesTokenKeysAndSetsCounterTtlOnlyAtFirstIncrement() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment("auth:resend:person@example.test")).thenReturn(1L, 2L);
        TokenStore store = new TokenStore(redis);

        store.store("verify", "secret", 7L, Duration.ofMinutes(15));
        when(values.getAndDelete("auth:verify:" + TokenHashing.sha256("secret"))).thenReturn("7");
        assertEquals(7L, store.consume("verify", "secret"));
        assertEquals(1L, store.incrementCounter("auth:resend:person@example.test", Duration.ofHours(1)));
        assertEquals(2L, store.incrementCounter("auth:resend:person@example.test", Duration.ofHours(1)));
        verify(values).set("auth:verify:" + TokenHashing.sha256("secret"), "7", Duration.ofMinutes(15));
        verify(redis).expire("auth:resend:person@example.test", Duration.ofHours(1));
    }

    @Test
    void loginRateLimiterAppliesWindowAndFailsOpenOnRedisOutage() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment("key")).thenReturn(1L, 5L);
        when(values.get("locked")).thenReturn("5");
        LoginRateLimiter limiter = new LoginRateLimiter(redis, properties());

        assertEquals("auth:loginfail:a@example.test:127.0.0.1", limiter.key("a@example.test", "127.0.0.1"));
        limiter.failure("key");
        verify(redis).expire("key", Duration.ofMinutes(15));
        assertEquals("RATE_LIMITED", assertThrows(ApiException.class, () -> limiter.failure("key")).getCode());
        assertEquals("RATE_LIMITED", assertThrows(ApiException.class, () -> limiter.rejectIfLocked("locked")).getCode());
        limiter.success("key");

        when(values.get("outage")).thenThrow(new IllegalStateException("redis"));
        when(values.increment("outage")).thenThrow(new IllegalStateException("redis"));
        assertDoesNotThrow(() -> limiter.rejectIfLocked("outage"));
        assertDoesNotThrow(() -> limiter.failure("outage"));
        doThrow(new IllegalStateException("redis")).when(redis).delete("outage");
        assertDoesNotThrow(() -> limiter.success("outage"));
    }

    private static AppProperties properties() { return properties("", ""); }
    private static AppProperties properties(String adminEmail, String adminPassword) {
        return new AppProperties("http://localhost:8080",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5, 15, 60, 240))),
                new AppProperties.Admin(adminEmail, adminPassword), List.of());
    }
}
