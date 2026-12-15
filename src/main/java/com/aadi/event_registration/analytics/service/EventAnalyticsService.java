package com.aadi.event_registration.analytics.service;

import com.aadi.event_registration.analytics.dto.TrackEventRequest;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.common.util.RedisJobLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Service
public class EventAnalyticsService {
    private static final Logger log = LoggerFactory.getLogger(EventAnalyticsService.class);
    public enum Action { VIEW, REGISTRATION_START }
    private final JdbcTemplate jdbc;
    private final EventRepository events;
    private final Clock clock;
    private final RedisJobLock jobLock;
    private final EventAnalyticsCleanupService cleanup;

    public EventAnalyticsService(JdbcTemplate jdbc, EventRepository events, Clock clock,
                                 RedisJobLock jobLock, EventAnalyticsCleanupService cleanup) {
        this.jdbc = jdbc; this.events = events; this.clock = clock;
        this.jobLock = jobLock; this.cleanup = cleanup;
    }

    @Transactional
    public void track(Long eventId, TrackEventRequest request, Action action) {
        var event = events.findById(eventId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
        if (event.getStatus() != EventStatus.PUBLISHED || event.isSuppressed() || event.isFlagged())
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found");
        LocalDate day = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        String source = normalizeSource(request.source());
        int inserted = jdbc.update("insert ignore into event_analytics_dedup(event_id,visitor_hash,action,event_day,source,created_at) values(?,?,?,?,?,?)",
                eventId, sha256(request.visitorId()), action.name(), day, source, clock.instant());
        if (inserted == 0) return;
        String column = action == Action.VIEW ? "views" : "registration_starts";
        jdbc.update("insert into event_analytics_daily(event_id,event_day,source," + column + ") values(?,?,?,1) " +
                        "on duplicate key update " + column + "=" + column + "+1",
                eventId, day, source);
    }

    @Scheduled(cron = "0 20 3 * * *")
    public void purgeOldDedupKeys() {
        try {
            jobLock.run("analytics-dedup-cleanup", Duration.ofMinutes(5), cleanup::purgeOldDedupKeys);
        } catch (RuntimeException failure) {
            log.warn("Analytics dedup cleanup failed ({})", failure.getClass().getSimpleName());
        }
    }

    private static String normalizeSource(String source) {
        if (source == null || source.isBlank()) return "DIRECT";
        return switch (source.trim().toUpperCase()) {
            case "SOCIAL", "EMAIL", "REFERRAL", "DIRECT" -> source.trim().toUpperCase();
            default -> "OTHER";
        };
    }
    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
