package com.aadi.event_registration.admin.service;

import com.aadi.event_registration.admin.dto.EventStatsResponse;
import com.aadi.event_registration.admin.dto.RevenueResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class AnalyticsService {
    private final JdbcTemplate jdbc;
    private final EventRepository events;

    public AnalyticsService(JdbcTemplate jdbc, EventRepository events) {
        this.jdbc = jdbc;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public EventStatsResponse eventStats(Long eventId) {
        Event event = events.findByIdIncludingDeleted(eventId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
        List<Long> aggregate = jdbc.query("""
                select
                  (select count(*) from registrations r where r.event_id=e.id and r.status='CONFIRMED') as confirmed_registrations,
                  (select coalesce(sum(r.seat_count),0) from registrations r where r.event_id=e.id and r.status='CONFIRMED') as confirmed_seats,
                  (select count(*) from registrations r where r.event_id=e.id and r.status='WAITLISTED') as waitlist_count,
                  (select count(*) from registrations r where r.event_id=e.id and r.status='CANCELLED') as cancelled_count,
                  (select count(*) from tickets t join registrations r on r.id=t.registration_id where r.event_id=e.id and t.status in ('CONFIRMED','USED')) as tickets_issued,
                  (select count(*) from tickets t join registrations r on r.id=t.registration_id where r.event_id=e.id and t.status='USED') as tickets_used
                from events e where e.id=?
                """, (rs, row) -> List.of(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getLong(5), rs.getLong(6)), eventId)
                .getFirst();
        long confirmedRegistrations = aggregate.get(0);
        long confirmedSeats = aggregate.get(1);
        long waitlistCount = aggregate.get(2);
        long cancelledCount = aggregate.get(3);
        long ticketsIssued = aggregate.get(4);
        long ticketsUsed = aggregate.get(5);
        BigDecimal checkIn = ticketsIssued == 0 ? zeroRate() : BigDecimal.valueOf(ticketsUsed)
                .divide(BigDecimal.valueOf(ticketsIssued), 4, RoundingMode.HALF_UP);
        BigDecimal occupancy = event.getMaxCapacity() == 0 ? zeroRate() : BigDecimal.valueOf(confirmedSeats)
                .divide(BigDecimal.valueOf(event.getMaxCapacity()), 4, RoundingMode.HALF_UP);
        return new EventStatsResponse(eventId, event.getTitle(), event.getStatus(), event.getMaxCapacity(),
                confirmedRegistrations, confirmedSeats, waitlistCount, cancelledCount, ticketsIssued,
                ticketsUsed, checkIn, occupancy);
    }

    @Transactional(readOnly = true)
    public RevenueResponse revenue(Long organiserId) {
        BigDecimal[] sums = jdbc.query("""
                select coalesce(sum(case when r.status='CONFIRMED' then r.amount_paid else 0 end),0),
                       coalesce(sum(case when r.cancel_reason='ATTENDEE_CANCELLED' then r.amount_paid-r.refund_amount else 0 end),0)
                from events e left join registrations r on r.event_id=e.id where e.organiser_id=?
                """, rs -> {
            rs.next();
            return new BigDecimal[]{rs.getBigDecimal(1), rs.getBigDecimal(2)};
        }, organiserId);
        List<RevenueResponse.EventRevenue> perEvent = jdbc.query("""
                select e.id,e.title,
                       coalesce(sum(case when r.status='CONFIRMED' then r.seat_count else 0 end),0) confirmed_seats,
                       coalesce(sum(case when r.status='CONFIRMED' then r.amount_paid else 0 end),0) gross_revenue
                from events e left join registrations r on r.event_id=e.id
                where e.organiser_id=? group by e.id,e.title order by e.id
                """, (rs, row) -> new RevenueResponse.EventRevenue(rs.getLong("id"), rs.getString("title"),
                rs.getLong("confirmed_seats"), rs.getBigDecimal("gross_revenue")), organiserId);
        BigDecimal gross = scale(sums[0]);
        BigDecimal retained = scale(sums[1]);
        return new RevenueResponse(organiserId, "USD", gross, retained, gross.add(retained), perEvent);
    }

    private static BigDecimal zeroRate() { return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP); }
    private static BigDecimal scale(BigDecimal value) { return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP); }
}
