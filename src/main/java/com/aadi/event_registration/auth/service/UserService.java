package com.aadi.event_registration.auth.service;

import com.aadi.event_registration.auth.dto.request.*;
import com.aadi.event_registration.auth.dto.response.*;
import com.aadi.event_registration.auth.entity.RefreshToken;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.RefreshTokenRepository;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String VERIFY_PURPOSE = "verify";
    private static final String RESET_PURPOSE = "pwreset";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenStore tokenStore;
    private final LoginRateLimiter loginRateLimiter;
    private final AppProperties properties;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final String dummyPasswordHash;

    public UserService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, TokenStore tokenStore,
                       LoginRateLimiter loginRateLimiter, AppProperties properties, Clock clock,
                       ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenStore = tokenStore;
        this.loginRateLimiter = loginRateLimiter;
        this.properties = properties;
        this.clock = clock;
        this.events = events;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (request.role() != Role.ATTENDEE && request.role() != Role.ORGANISER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Role must be ATTENDEE or ORGANISER");
        }
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_USED", "Email is already registered");
        }
        User user = User.builder()
                .name(request.name().trim())
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .role(request.role())
                .isVerified(false)
                .isActive(true)
                .createdAt(clock.instant())
                .build();
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_USED", "Email is already registered");
        }
        publishTokenEmail(user, VERIFY_PURPOSE, properties.tokens().emailVerifyTtl(),
                "verify-email.html", "Verify your email address", "/api/auth/verify-email?token=");
        return RegisterResponse.from(user);
    }

    @Transactional
    public LoginResponse login(LoginRequest request, String ipAddress) {
        String email = normalizeEmail(request.email());
        String rateKey = loginRateLimiter.key(email, ipAddress == null ? "unknown" : ipAddress);
        loginRateLimiter.rejectIfLocked(rateKey);
        User user = userRepository.findByEmail(email).orElse(null);
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                user == null ? dummyPasswordHash : user.getPassword());
        if (user == null || !passwordMatches) {
            loginRateLimiter.failure(rateKey);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }
        if (user.isBannedAt(clock.instant())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_BANNED", "This account is currently suspended");
        }
        loginRateLimiter.success(rateKey);
        if (!user.isVerified()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Email address is not verified");
        }
        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "Account is disabled");
        }
        String refreshToken = createRefreshToken(user, UUID.randomUUID().toString());
        return LoginResponse.of(jwtService.generateToken(user), refreshToken,
                properties.jwt().accessTtl().toSeconds(), UserResponse.from(user));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse refresh(String rawToken) {
        String hash = TokenHashing.sha256(rawToken);
        RefreshToken stored = refreshTokenRepository.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID", "Refresh token is invalid"));
        Instant now = clock.instant();
        if (stored.getRevokedAt() != null) {
            refreshTokenRepository.revokeFamily(stored.getFamilyId(), now);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REUSED", "Refresh token reuse detected");
        }
        if (!stored.getExpiresAt().isAfter(now)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID", "Refresh token is invalid");
        }
        User user = stored.getUser();
        if (!user.isActive() || user.isBannedAt(now)) {
            refreshTokenRepository.revokeFamily(stored.getFamilyId(), now);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID", "Refresh token is invalid");
        }
        if (refreshTokenRepository.revokeIfActive(stored.getId(), now) != 1) {
            refreshTokenRepository.revokeFamily(stored.getFamilyId(), now);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REUSED", "Refresh token reuse detected");
        }
        String nextRefreshToken = createRefreshToken(user, stored.getFamilyId());
        return LoginResponse.of(jwtService.generateToken(user), nextRefreshToken,
                properties.jwt().accessTtl().toSeconds(), UserResponse.from(user));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void logout(String rawToken) {
        refreshTokenRepository.findByTokenHash(TokenHashing.sha256(rawToken)).ifPresent(token ->
                refreshTokenRepository.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        Long userId = tokenStore.consume(VERIFY_PURPOSE, rawToken);
        if (userId == null) throw invalidToken();
        User user = userRepository.findById(userId).orElseThrow(UserService::invalidToken);
        if (!user.isVerified()) {
            user.setVerified(true);
            userRepository.save(user);
        }
    }

    @Transactional
    public void resendVerification(String emailInput) {
        String email = normalizeEmail(emailInput);
        if (!allowEmailAction(email, "resend")) return;
        userRepository.findByEmail(email).filter(user -> !user.isVerified()).ifPresent(user ->
                publishTokenEmail(user, VERIFY_PURPOSE, properties.tokens().emailVerifyTtl(),
                        "verify-email.html", "Verify your email address", "/api/auth/verify-email?token="));
    }

    @Transactional
    public void forgotPassword(String emailInput) {
        String email = normalizeEmail(emailInput);
        if (!allowEmailAction(email, "forgot")) return;
        userRepository.findByEmail(email).filter(user -> user.isVerified() && user.isActive()).ifPresent(user ->
                publishTokenEmail(user, RESET_PURPOSE, properties.tokens().passwordResetTtl(),
                        "password-reset.html", "Reset your password", "/api/auth/reset-password?token="));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void resetPassword(ResetPasswordRequest request) {
        Long userId = tokenStore.consume(RESET_PURPOSE, request.token());
        if (userId == null) throw invalidToken();
        User user = userRepository.findById(userId).orElseThrow(UserService::invalidToken);
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setVerified(true);
        userRepository.save(user);
        refreshTokenRepository.revokeAllForUser(userId, clock.instant());
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));
        return UserResponse.from(user);
    }

    private String createRefreshToken(User user, String familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(TokenHashing.sha256(raw));
        token.setFamilyId(familyId);
        token.setCreatedAt(clock.instant());
        token.setExpiresAt(clock.instant().plus(properties.jwt().refreshTtl()));
        refreshTokenRepository.save(token);
        return raw;
    }

    private void publishTokenEmail(User user, String purpose, java.time.Duration ttl,
                                   String template, String subject, String path) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokenStore.store(purpose, raw, user.getId(), ttl);
        events.publishEvent(new AuthEmailEvent(user.getEmail(), subject, template,
                properties.baseUrl() + path + raw));
    }

    private boolean allowEmailAction(String email, String action) {
        try {
            String key = "auth:" + action + ":" + email;
            Long count = tokenStoreRedisIncrement(key);
            return count == null || count <= 3;
        } catch (RuntimeException unavailable) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TOKEN_STORE_UNAVAILABLE",
                    "Token service is temporarily unavailable");
        }
    }

    private Long tokenStoreRedisIncrement(String key) {
        return tokenStore.incrementCounter(key, java.time.Duration.ofHours(1));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException invalidToken() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Token is invalid or expired");
    }
}
