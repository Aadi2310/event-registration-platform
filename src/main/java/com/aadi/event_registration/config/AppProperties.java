package com.aadi.event_registration.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String baseUrl,
        @Valid Jwt jwt,
        @Valid Tokens tokens,
        @Valid Login login,
        @Valid Refund refund,
        @Valid Waitlist waitlist,
        @Valid Team team,
        @Valid Checkin checkin,
        @Valid Mail mail,
        @Valid Admin admin,
        List<String> corsAllowedOrigins
) {
    public record Jwt(@NotBlank @Size(min = 32) String secret, Duration accessTtl, Duration refreshTtl) {}
    public record Tokens(Duration emailVerifyTtl, Duration passwordResetTtl) {}
    public record Login(@Min(1) int maxFailures, Duration window) {}
    public record Refund(String tiers) {}
    public record Waitlist(@Min(0) int defaultCap, @Min(0) int maxCap) {}
    public record Team(@Min(1) int minSize, @Min(1) int maxSize) {}
    public record Checkin(Duration opensBefore) {}
    public record Mail(String from, Retry retry) {
        public record Retry(@Min(1) int maxAttempts, @Size(min = 1) List<Integer> backoffMinutes) {}
    }
    public record Admin(String bootstrapEmail, String bootstrapPassword) {}
}
