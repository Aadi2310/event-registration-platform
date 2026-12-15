package com.aadi.event_registration.event;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.dto.request.UpdateEventRequest;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.event.service.EventService;
import com.aadi.event_registration.event.service.EventLifecycleService;
import com.aadi.event_registration.event.service.EventLifecycleTransitionService;
import com.aadi.event_registration.registration.service.RefundPolicy;
import com.aadi.event_registration.waitlist.service.WaitlistService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventLifecycleUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void unpublishIsRejectedWhenWaitlistIsNotEmpty() {
        EventRepository events = mock(EventRepository.class);
        Event event = event(EventStatus.PUBLISHED, 9L);
        when(events.findByIdForUpdate(7L)).thenReturn(Optional.of(event));
        when(events.countActiveRegistrations(7L)).thenReturn(1L);

        ApiException error = assertThrows(ApiException.class, () -> service(events).unpublish(7L, 9L));

        assertEquals("HAS_ACTIVE_REGISTRATIONS", error.getCode());
        verify(events, never()).save(any());
    }

    @Test
    void anotherOrganiserCannotEditAnEvent() {
        EventRepository events = mock(EventRepository.class);
        when(events.findByIdForUpdate(7L)).thenReturn(Optional.of(event(EventStatus.DRAFT, 9L)));
        UpdateEventRequest request = new UpdateEventRequest("Updated", null, "Hall",
                Instant.parse("2027-02-01T10:00:00Z"), Instant.parse("2027-02-01T12:00:00Z"),
                20, 50, new BigDecimal("10.00"));

        ApiException error = assertThrows(ApiException.class, () -> service(events).update(7L, 11L, request));

        assertEquals("NOT_EVENT_OWNER", error.getCode());
        verify(events, never()).save(any());
    }

    @Test
    void privateDraftIsHiddenFromAnotherOrganiser() {
        EventRepository events = mock(EventRepository.class);
        when(events.findById(7L)).thenReturn(Optional.of(event(EventStatus.DRAFT, 9L)));

        ApiException error = assertThrows(ApiException.class,
                () -> service(events).getEventById(7L, 11L, Role.ORGANISER));

        assertEquals(404, error.getStatus().value());
        assertEquals("NOT_FOUND", error.getCode());
    }

    @Test
    void completedEventIsHiddenFromPublicDetailRequests() {
        EventRepository events = mock(EventRepository.class);
        when(events.findById(7L)).thenReturn(Optional.of(event(EventStatus.COMPLETED, 9L)));

        ApiException error = assertThrows(ApiException.class,
                () -> service(events).getEventById(7L, null, null));

        assertEquals(404, error.getStatus().value());
        assertEquals("NOT_FOUND", error.getCode());
    }

    @Test
    void lifecycleMovesPublishedEventsAndExpiresWaitlistAtStart() {
        EventRepository events = mock(EventRepository.class);
        Event due = event(EventStatus.PUBLISHED, 9L);
        due.setEventDateTime(CLOCK.instant().minusSeconds(1));
        when(events.findDueStartIds(EventStatus.PUBLISHED, CLOCK.instant())).thenReturn(List.of(7L));
        when(events.findDueCompletionIds(EventStatus.ONGOING, CLOCK.instant())).thenReturn(List.of());
        when(events.findByIdForUpdate(7L)).thenReturn(Optional.of(due));

        new EventLifecycleService(events, new EventLifecycleTransitionService(events), CLOCK).advanceDueEvents();

        assertEquals(EventStatus.ONGOING, due.getStatus());
        verify(events).findByIdForUpdate(7L);
        verify(events).expireWaitlistAtStart(7L, CLOCK.instant());
        verify(events).save(due);
    }

    @Test
    void lifecycleRechecksStateAfterTakingTheEventLock() {
        EventRepository events = mock(EventRepository.class);
        Event event = event(EventStatus.COMPLETED, 9L);
        when(events.findByIdForUpdate(7L)).thenReturn(Optional.of(event));

        new EventLifecycleTransitionService(events).start(7L, CLOCK.instant());

        assertEquals(EventStatus.COMPLETED, event.getStatus());
        verify(events, never()).expireWaitlistAtStart(anyLong(), any());
        verify(events, never()).save(any());
    }

    @Test
    void capacityIncreaseRunsWaitlistPromotionInsideTheUpdateFlow() {
        EventRepository events = mock(EventRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        Event published = event(EventStatus.PUBLISHED, 9L);
        when(events.findByIdForUpdate(7L)).thenReturn(Optional.of(published));
        when(events.countConfirmedSeats(7L)).thenReturn(12L);
        when(events.save(any(Event.class))).thenAnswer(invocation -> invocation.getArgument(0));
        UpdateEventRequest request = new UpdateEventRequest("Sample", null, "Hall",
                published.getEventDateTime(), published.getEndDate(), 25, 50, new BigDecimal("10.00"));

        service(events, waitlist).update(7L, 9L, request);

        verify(waitlist).promoteWhilePossible(published);
    }

    @Test
    void capacityBelowConfirmedSeatsIsRejected() {
        EventRepository events = mock(EventRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        Event published = event(EventStatus.PUBLISHED, 9L);
        when(events.findByIdForUpdate(7L)).thenReturn(Optional.of(published));
        when(events.countConfirmedSeats(7L)).thenReturn(21L);
        UpdateEventRequest request = new UpdateEventRequest("Sample", null, "Hall",
                published.getEventDateTime(), published.getEndDate(), 20, 50, new BigDecimal("10.00"));

        ApiException error = assertThrows(ApiException.class, () -> service(events, waitlist).update(7L, 9L, request));

        assertEquals("CAPACITY_BELOW_CONFIRMED", error.getCode());
        verify(waitlist, never()).promoteWhilePossible(any());
        verify(events, never()).save(any());
    }

    @Test
    void refundTiersUseFixedClockBoundariesAndMoneyScale() {
        RefundPolicy policy = new RefundPolicy(CLOCK, properties());
        BigDecimal amount = new BigDecimal("19.99");

        assertEquals(new BigDecimal("19.99"), policy.refund(amount, CLOCK.instant().plus(Duration.ofHours(168))));
        assertEquals(new BigDecimal("10.00"), policy.refund(amount, CLOCK.instant().plus(Duration.ofHours(167).plusMinutes(59))));
        assertEquals(new BigDecimal("10.00"), policy.refund(amount, CLOCK.instant().plus(Duration.ofHours(48))));
        assertEquals(new BigDecimal("0.00"), policy.refund(amount, CLOCK.instant().plus(Duration.ofHours(47).plusMinutes(59))));
        assertEquals(new BigDecimal("0.00"), policy.refund(BigDecimal.ZERO, CLOCK.instant().plus(Duration.ofHours(200))));
    }

    private EventService service(EventRepository events) {
        return service(events, mock(WaitlistService.class));
    }

    private EventService service(EventRepository events, WaitlistService waitlist) {
        return new EventService(events, mock(UserRepository.class), properties(), CLOCK, waitlist);
    }

    private static Event event(EventStatus status, Long ownerId) {
        User owner = User.builder().id(ownerId).name("Owner").email("owner@example.test").build();
        Event event = new Event();
        event.setId(7L);
        event.setOrganiser(owner);
        event.setStatus(status);
        event.setTitle("Sample");
        event.setVenue("Hall");
        event.setEventDateTime(Instant.parse("2027-02-01T10:00:00Z"));
        event.setEndDate(Instant.parse("2027-02-01T12:00:00Z"));
        event.setMaxCapacity(20);
        event.setWaitlistCap(50);
        event.setTicketPrice(new BigDecimal("10.00"));
        return event;
    }

    private static AppProperties properties() {
        return new AppProperties("http://localhost:8080",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5, 15, 60, 240))),
                new AppProperties.Admin("", ""), List.of());
    }
}
