package com.aadi.event_registration.analytics.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;

@Service
public class EventAnalyticsCleanupService {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public EventAnalyticsCleanupService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public void purgeOldDedupKeys() {
        jdbc.update("delete from event_analytics_dedup where created_at < ?",
                clock.instant().minus(Duration.ofDays(45)));
    }
}
