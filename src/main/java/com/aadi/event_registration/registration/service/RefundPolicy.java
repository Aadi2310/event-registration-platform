package com.aadi.event_registration.registration.service;

import com.aadi.event_registration.config.AppProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public class RefundPolicy {
    private final Clock clock;
    private final AppProperties properties;

    public RefundPolicy(Clock clock, AppProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    public BigDecimal refund(BigDecimal amountPaid, Instant eventDate) {
        if (amountPaid.signum() == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        long hoursBefore = Math.max(0, Duration.between(clock.instant(), eventDate).toHours());
        int percent = 0;
        for (String tier : properties.refund().tiers().split(",")) {
            String[] parts = tier.trim().split(":", 2);
            long threshold = Long.parseLong(parts[0].trim().replaceAll("h$", ""));
            int configuredPercent = Integer.parseInt(parts[1].trim());
            if (hoursBefore >= threshold) {
                percent = configuredPercent;
                break;
            }
        }
        return amountPaid.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
