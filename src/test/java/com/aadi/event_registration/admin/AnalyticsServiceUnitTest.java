package com.aadi.event_registration.admin;

import com.aadi.event_registration.admin.dto.RevenueResponse;
import com.aadi.event_registration.admin.service.AnalyticsService;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import org.mockito.ArgumentMatchers;
import static org.mockito.Mockito.*;

class AnalyticsServiceUnitTest {
    @Test
    void eventStatsCalculatesRatesAndHandlesZeroTickets() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EventRepository events = mock(EventRepository.class);
        Event event = new Event(); event.setId(4L); event.setTitle("Deleted event");
        event.setStatus(EventStatus.COMPLETED); event.setMaxCapacity(10);
        when(events.findByIdIncludingDeleted(4L)).thenReturn(Optional.of(event));
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<List<Long>>>any(), eq(4L)))
                .thenReturn(List.of(List.of(2L, 5L, 1L, 1L, 4L, 2L)));
        AnalyticsService service = new AnalyticsService(jdbc, events);

        var stats = service.eventStats(4L);

        assertEquals(2L, stats.confirmedRegistrations());
        assertEquals(new BigDecimal("0.5000"), stats.checkInRate());
        assertEquals(new BigDecimal("0.5000"), stats.occupancyRate());

        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<List<Long>>>any(), eq(4L)))
                .thenReturn(List.of(List.of(0L, 0L, 0L, 0L, 0L, 0L)));
        assertEquals(new BigDecimal("0.0000"), service.eventStats(4L).checkInRate());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.eventStats(99L)).getCode());
    }

    @Test
    void revenueScalesAggregatesAndReturnsPerEventBreakdown() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EventRepository events = mock(EventRepository.class);
        when(jdbc.query(anyString(), ArgumentMatchers.<ResultSetExtractor<BigDecimal[]>>any(), eq(9L)))
                .thenReturn(new BigDecimal[]{new BigDecimal("12.5"), new BigDecimal("2.125" )});
        var item = new RevenueResponse.EventRevenue(4L, "Meetup", 2L, new BigDecimal("12.50"));
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<RevenueResponse.EventRevenue>>any(), eq(9L)))
                .thenReturn(List.of(item));

        var result = new AnalyticsService(jdbc, events).revenue(9L);

        assertEquals("USD", result.currency());
        assertEquals(new BigDecimal("12.50"), result.grossRevenue());
        assertEquals(new BigDecimal("2.13"), result.retainedCancellationFees());
        assertEquals(new BigDecimal("14.63"), result.totalRevenue());
        assertEquals(List.of(item), result.perEvent());
    }
}
