package com.aadi.event_registration.event;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.dto.request.CreateEventRequest;
import com.aadi.event_registration.event.dto.request.UpdateEventRequest;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.event.service.EventService;
import com.aadi.event_registration.waitlist.service.WaitlistService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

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

class EventServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);
    private static final Instant START = CLOCK.instant().plus(Duration.ofDays(10));
    private static final Instant END = START.plus(Duration.ofHours(3));

    @Test
    void createsDraftWithNormalizedFieldsAndConfiguredWaitlistCap() {
        EventRepository events = mock(EventRepository.class);
        UserRepository users = mock(UserRepository.class);
        User organiser = user(1L, "organiser@example.test");
        when(users.findById(1L)).thenReturn(Optional.of(organiser));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service(events, users, mock(WaitlistService.class)).createEvent(
                new CreateEventRequest(" Meetup ", "  ", " Hall ", START, END, 20, null,
                        new BigDecimal("2.5"), " ", " "), 1L);

        assertEquals(EventStatus.DRAFT, response.status());
        assertEquals("Meetup", response.title());
        assertNull(response.description());
        assertEquals("Other", response.category());
        assertNull(response.coverImageUrl());
        assertEquals("Hall", response.venue());
        assertEquals(50, response.waitlistCap());
        assertEquals(new BigDecimal("2.50"), response.ticketPrice());
        assertEquals(CLOCK.instant(), response.createdAt());
    }

    @Test
    void createRejectsInvalidDatesMissingOrganiserAndWaitlistAboveConfiguredMaximum() {
        EventRepository events = mock(EventRepository.class);
        UserRepository users = mock(UserRepository.class);
        EventService service = service(events, users, mock(WaitlistService.class));
        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class, () -> service.createEvent(
                new CreateEventRequest("A", null, "B", CLOCK.instant(), END, 1, 1, BigDecimal.ZERO), 1L)).getCode());

        when(users.findById(1L)).thenReturn(Optional.empty());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class, () -> service.createEvent(
                createRequest(5, 1001), 1L)).getCode());
        when(users.findById(1L)).thenReturn(Optional.of(user(1L, "organiser@example.test")));
        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class, () -> service.createEvent(
                createRequest(5, 1001), 1L)).getCode());
    }

    @Test
    void publicAndOrganiserListsNormalizeFiltersAndClampPagination() {
        EventRepository events = mock(EventRepository.class);
        when(events.findPublicEvents(eq(EventStatus.PUBLISHED), eq(CLOCK.instant()), eq("music"),
                eq(START), eq(END), eq(true), eq("Music"), any(Pageable.class))).thenReturn(Page.empty());
        when(events.findPublicEvents(eq(EventStatus.PUBLISHED), eq(CLOCK.instant()), nullable(String.class),
                nullable(Instant.class), nullable(Instant.class), nullable(Boolean.class), nullable(String.class),
                any(Pageable.class))).thenReturn(Page.empty());
        when(events.findByOrganiser_Id(eq(1L), any(Pageable.class))).thenReturn(Page.empty());
        when(events.findByOrganiser_IdAndStatus(eq(1L), eq(EventStatus.DRAFT), any(Pageable.class))).thenReturn(Page.empty());
        EventService service = service(events, mock(UserRepository.class), mock(WaitlistService.class));

        service.getPublicEvents(" music ", START, END, true, " Music ", -5, 150);
        service.getPublicEvents("  ", null, null, null, 1, 0);
        service.getOrganiserEvents(1L, null, -1, 0);
        service.getOrganiserEvents(1L, EventStatus.DRAFT, 0, 101);

        verify(events).findPublicEvents(eq(EventStatus.PUBLISHED), eq(CLOCK.instant()), eq("music"),
                eq(START), eq(END), eq(true), eq("Music"),
                eq(PageRequest.of(0, 100, Sort.by(Sort.Order.desc("featured"), Sort.Order.asc("eventDateTime")))));
        verify(events).findByOrganiser_Id(eq(1L), eq(PageRequest.of(0, 1, Sort.by(Sort.Order.asc("eventDateTime")))));
        verify(events).findByOrganiser_IdAndStatus(eq(1L), eq(EventStatus.DRAFT),
                eq(PageRequest.of(0, 100, Sort.by(Sort.Order.asc("eventDateTime")))));
    }

    @Test
    void detailVisibilityAllowsPublishedAndOwnerButHidesOtherStatesAndFlags() {
        EventRepository events = mock(EventRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(events.findById(8L)).thenReturn(Optional.of(event));
        EventService service = service(events, mock(UserRepository.class), mock(WaitlistService.class));

        assertEquals(EventStatus.PUBLISHED, service.getEventById(8L, null, Role.ATTENDEE).status());
        assertEquals(EventStatus.PUBLISHED, service.getEventById(8L, 1L, Role.ORGANISER).status());
        event.setFlagged(true);
        assertEquals(EventStatus.PUBLISHED, service.getEventById(8L, null, Role.ADMIN).status());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.getEventById(8L, null, Role.ATTENDEE)).getCode());
        event.setFlagged(false); event.setStatus(EventStatus.COMPLETED);
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.getEventById(8L, null, Role.ATTENDEE)).getCode());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.getEventById(99L, null, Role.ADMIN)).getCode());
    }

    @Test
    void draftUpdateTrimsFieldsAndRejectsNonOwnerOrInvalidDates() {
        EventRepository events = mock(EventRepository.class);
        Event draft = event(EventStatus.DRAFT);
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(draft));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventService service = service(events, mock(UserRepository.class), mock(WaitlistService.class));

        var updated = service.update(8L, 1L, update(" New title ", 8, START, END, 10));
        assertEquals("New title", updated.title());
        assertNull(updated.description());
        assertEquals("Updated", updated.category());
        assertEquals("Room 2", updated.venue());
        assertEquals(new BigDecimal("25.00"), updated.ticketPrice());

        assertEquals("NOT_EVENT_OWNER", assertThrows(ApiException.class,
                () -> service.update(8L, 2L, update("X", 8, START, END, 10))).getCode());
        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class,
                () -> service.update(8L, 1L, update("X", 8, CLOCK.instant(), END, 10))).getCode());
    }

    @Test
    void publishedUpdateLocksDateAndPriceAndEnforcesCapacityBeforePromoting() {
        EventRepository events = mock(EventRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        Event published = event(EventStatus.PUBLISHED);
        published.setMaxCapacity(5);
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(published));
        when(events.countConfirmedSeats(8L)).thenReturn(4L);
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventService service = service(events, mock(UserRepository.class), waitlist);

        var updated = service.update(8L, 1L, update(" Updated ", 8, START, END, 10));
        assertEquals(8, updated.maxCapacity());
        verify(waitlist).promoteWhilePossible(published);

        assertEquals("FIELD_LOCKED", assertThrows(ApiException.class,
                () -> service.update(8L, 1L, update("X", 8, START.plusSeconds(60), END, 10))).getCode());
        assertEquals("CAPACITY_BELOW_CONFIRMED", assertThrows(ApiException.class,
                () -> service.update(8L, 1L, update("X", 3, START, END, 10))).getCode());
        published.setStatus(EventStatus.COMPLETED);
        assertEquals("FIELD_LOCKED", assertThrows(ApiException.class,
                () -> service.update(8L, 1L, update("X", 8, START, END, 10))).getCode());
    }

    @Test
    void publishRequiresOwnerDraftAndFutureCompleteEvent() {
        EventRepository events = mock(EventRepository.class);
        Event draft = event(EventStatus.DRAFT);
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(draft));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventService service = service(events, mock(UserRepository.class), mock(WaitlistService.class));

        assertEquals(EventStatus.PENDING_REVIEW, service.publish(8L, 1L).status());
        assertEquals("INVALID_STATE_TRANSITION", assertThrows(ApiException.class,
                () -> service.publish(8L, 1L)).getCode());
        draft.setStatus(EventStatus.DRAFT); draft.setTitle(" ");
        assertEquals("INVALID_STATE_TRANSITION", assertThrows(ApiException.class,
                () -> service.publish(8L, 1L)).getCode());
        draft.setTitle("Event"); draft.setEventDateTime(CLOCK.instant());
        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class,
                () -> service.publish(8L, 1L)).getCode());
    }

    @Test
    void moderatorCanApproveOrRejectOnlyPendingFutureEvents() {
        EventRepository events = mock(EventRepository.class);
        UserRepository users = mock(UserRepository.class);
        Event pending = event(EventStatus.PENDING_REVIEW);
        User moderator = user(3L, "admin@example.test");
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(pending));
        when(users.findById(3L)).thenReturn(Optional.of(moderator));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventService service = service(events, users, mock(WaitlistService.class));

        assertEquals(EventStatus.PUBLISHED, service.approve(8L, 3L).status());
        pending.setStatus(EventStatus.PENDING_REVIEW); pending.setEventDateTime(CLOCK.instant());
        assertEquals("EVENT_ALREADY_STARTED", assertThrows(ApiException.class,
                () -> service.approve(8L, 3L)).getCode());
        pending.setEventDateTime(START);
        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class,
                () -> service.reject(8L, 3L, " ")).getCode());
        assertEquals(EventStatus.REJECTED, service.reject(8L, 3L, "  Fix details ").status());
        pending.setStatus(EventStatus.DRAFT);
        assertEquals("INVALID_STATE_TRANSITION", assertThrows(ApiException.class,
                () -> service.reject(8L, 3L, "reason")).getCode());
    }

    @Test
    void flagsCanBeSetAndClearedAndNeedAReason() {
        EventRepository events = mock(EventRepository.class);
        UserRepository users = mock(UserRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(event));
        when(users.findById(3L)).thenReturn(Optional.of(user(3L, "admin@example.test")));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventService service = service(events, users, mock(WaitlistService.class));

        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class,
                () -> service.flag(8L, 3L, " ")).getCode());
        assertEquals("policy", service.flag(8L, 3L, " policy ").flagReason());
        assertFalse(service.clearFlag(8L).flagged());
        assertNull(event.getFlaggedBy());
    }

    @Test
    void unpublishAndDeleteEnforceActiveStateRules() {
        EventRepository events = mock(EventRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(event));
        when(events.countActiveRegistrations(8L)).thenReturn(1L, 0L);
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventService service = service(events, mock(UserRepository.class), mock(WaitlistService.class));

        assertEquals("HAS_ACTIVE_REGISTRATIONS", assertThrows(ApiException.class,
                () -> service.unpublish(8L, 1L)).getCode());
        assertEquals(EventStatus.DRAFT, service.unpublish(8L, 1L).status());
        event.setStatus(EventStatus.PUBLISHED);
        assertEquals("INVALID_STATE_TRANSITION", assertThrows(ApiException.class,
                () -> service.delete(8L, 1L, Role.ORGANISER)).getCode());
        event.setStatus(EventStatus.COMPLETED);
        service.delete(8L, 1L, Role.ORGANISER);
        assertEquals(CLOCK.instant(), event.getDeletedAt());
        event.setStatus(EventStatus.CANCELLED);
        service.delete(8L, 99L, Role.ADMIN);
        assertEquals(3, mockingDetails(events).getInvocations().stream()
                .filter(invocation -> invocation.getMethod().getName().equals("save")).count());
    }

    @Test
    void featureSuppressionOwnershipAndCountsUseTheRepository() {
        EventRepository events = mock(EventRepository.class);
        Event event = event(EventStatus.DRAFT);
        when(events.findByIdForUpdate(8L)).thenReturn(Optional.of(event));
        when(events.findById(8L)).thenReturn(Optional.of(event));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(events.countConfirmedSeats(8L)).thenReturn(9L);
        when(events.countWaitlisted(8L)).thenReturn(4L);
        EventService service = service(events, mock(UserRepository.class), mock(WaitlistService.class));

        assertTrue(service.setFeatured(8L, true).featured());
        assertTrue(service.setSuppressed(8L, true).suppressed());
        assertTrue(service.isOwner(8L, 1L));
        assertFalse(service.isOwner(8L, 2L));
        assertFalse(service.isOwner(100L, 2L));
        assertEquals(9L, service.getAvailabilityConfirmedSeats(8L));
        assertEquals(4L, service.getWaitlistCount(8L));
    }

    private static CreateEventRequest createRequest(int capacity, int waitlistCap) {
        return new CreateEventRequest("Event", null, "Hall", START, END, capacity, waitlistCap,
                new BigDecimal("25.00"));
    }

    private static UpdateEventRequest update(String title, int capacity, Instant start, Instant end, int waitlistCap) {
        return new UpdateEventRequest(title, "  ", " Room 2 ", start, end, capacity, waitlistCap,
                new BigDecimal("25.00"), " Updated ", "  ");
    }

    private static Event event(EventStatus status) {
        Event event = new Event();
        event.setId(8L); event.setTitle("Event"); event.setDescription("Description"); event.setCategory("Music");
        event.setVenue("Hall"); event.setEventDateTime(START); event.setEndDate(END); event.setMaxCapacity(10);
        event.setWaitlistCap(50); event.setTicketPrice(new BigDecimal("25.00")); event.setOrganiser(user(1L, "organiser@example.test"));
        event.setStatus(status); event.setCreatedAt(CLOCK.instant()); event.setUpdatedAt(CLOCK.instant());
        return event;
    }

    private static User user(Long id, String email) {
        return User.builder().id(id).name("Person").email(email).role(Role.ORGANISER)
                .isActive(true).createdAt(CLOCK.instant()).build();
    }

    private static EventService service(EventRepository events, UserRepository users, WaitlistService waitlist) {
        AppProperties properties = new AppProperties("http://localhost:8080",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5))),
                new AppProperties.Admin("", ""), List.of());
        return new EventService(events, users, properties, CLOCK, waitlist);
    }
}
