package com.aadi.event_registration.analytics;

import com.aadi.event_registration.analytics.service.EventAnalyticsCleanupService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventAnalyticsCleanupServiceUnitTest {
    @Test
    void deletesDedupRowsOlderThanFortyFiveDays() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
        new EventAnalyticsCleanupService(jdbc, clock).purgeOldDedupKeys();

        verify(jdbc).update(eq("delete from event_analytics_dedup where created_at < ?"),
                eq(clock.instant().minus(Duration.ofDays(45))));
    }
}
