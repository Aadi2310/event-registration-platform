package com.aadi.event_registration.analytics;

import com.aadi.event_registration.analytics.dto.TrackEventRequest;
import com.aadi.event_registration.analytics.service.EventAnalyticsCleanupService;
import com.aadi.event_registration.analytics.service.EventAnalyticsService;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.util.RedisJobLock;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventAnalyticsServiceUnitTest {
    @Test
    void recordsSeparateDedupKeysForDifferentSources() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EventRepository events = mock(EventRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
        Event event = new Event();
        event.setStatus(EventStatus.PUBLISHED);
        when(events.findById(8L)).thenReturn(Optional.of(event));
        when(jdbc.update(contains("event_analytics_dedup"), any(Object[].class))).thenReturn(1);
        EventAnalyticsService service = new EventAnalyticsService(jdbc, events, clock,
                mock(RedisJobLock.class), mock(EventAnalyticsCleanupService.class));

        service.track(8L, new TrackEventRequest("visitor-1", "DIRECT"), EventAnalyticsService.Action.VIEW);
        service.track(8L, new TrackEventRequest("visitor-1", "SOCIAL"), EventAnalyticsService.Action.VIEW);

        verify(jdbc, times(2)).update(contains("event_analytics_dedup"), any(Object[].class));
    }
}
