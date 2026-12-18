package com.aadi.event_registration.registration;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.registration.dto.RegisterForEventRequest;
import com.aadi.event_registration.registration.dto.TeamMemberRequest;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.entity.RefundStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.repository.TeamRegistrationRepository;
import com.aadi.event_registration.registration.service.RefundPolicy;
import com.aadi.event_registration.registration.service.RegistrationService;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.waitlist.service.WaitlistService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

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

class RegistrationCoreUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void registrationLocksEventThenConfirmsAndIssuesTickets() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        Event event = event(EventStatus.PUBLISHED);
        User user = user();
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        when(users.findById(7L)).thenReturn(Optional.of(user));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(false);
        when(registrations.sumSeatsByEventAndStatus(5L, RegistrationStatus.CONFIRMED)).thenReturn(0L);
        when(registrations.saveAndFlush(any())).thenAnswer(invocation -> {
            Registration saved = invocation.getArgument(0);
            saved.setId(19L);
            return saved;
        });
        when(waitlist.makeTickets(any(), any(), anyList())).thenReturn(List.of());
        RegistrationService service = service(eventRepo, registrations, users, tickets, waitlist);

        var result = service.register(5L, 7L, Role.ATTENDEE, new RegisterForEventRequest(null));

        assertEquals("CONFIRMED", result.status());
        assertEquals(1, result.seatCount());
        assertEquals(new BigDecimal("25.00"), result.amountPaid());
        var order = inOrder(eventRepo, users, registrations);
        order.verify(eventRepo).findByIdForUpdate(5L);
        order.verify(users).findById(7L);
    }

    @Test
    void duplicateRegistrationIsRejected() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        when(users.findById(7L)).thenReturn(Optional.of(user()));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(true);

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations, users,
                mock(TicketRepository.class), mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE,
                new RegisterForEventRequest(null)));

        assertEquals("ALREADY_REGISTERED", error.getCode());
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void registrationRejectsOrganiserRoleAndSuppressedEvent() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        RegistrationService service = service(eventRepo, registrations, users,
                mock(TicketRepository.class), mock(WaitlistService.class));

        ApiException roleError = assertThrows(ApiException.class, () -> service.register(5L, 7L, Role.ORGANISER,
                new RegisterForEventRequest(null)));
        assertEquals("ACCESS_DENIED", roleError.getCode());
        verify(users, never()).findById(anyLong());

        event.setSuppressed(true);
        ApiException closedError = assertThrows(ApiException.class, () -> service.register(5L, 7L, Role.ATTENDEE,
                new RegisterForEventRequest(null)));
        assertEquals("EVENT_NOT_OPEN", closedError.getCode());
    }

    @Test
    void fullEventWithoutWaitlistRejectsRegistration() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        event.setMaxCapacity(1);
        event.setWaitlistCap(0);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        when(users.findById(7L)).thenReturn(Optional.of(user()));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(false);
        when(registrations.sumSeatsByEventAndStatus(5L, RegistrationStatus.CONFIRMED)).thenReturn(1L);

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations, users,
                mock(TicketRepository.class), mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE,
                new RegisterForEventRequest(null)));

        assertEquals("EVENT_FULL", error.getCode());
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void duplicateEmailsWithinTeamAreRejectedBeforePersistence() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        when(users.findById(7L)).thenReturn(Optional.of(user()));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(false);
        RegisterForEventRequest request = new RegisterForEventRequest(List.of(
                new TeamMemberRequest("Member One", "same@example.test"),
                new TeamMemberRequest("Member Two", "SAME@example.test")));

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations, users,
                mock(TicketRepository.class), mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE, request));

        assertEquals("DUPLICATE_MEMBER", error.getCode());
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void teamMemberCannotReuseTheLeadEmail() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event(EventStatus.PUBLISHED)));
        when(users.findById(7L)).thenReturn(Optional.of(user()));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(false);

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations, users,
                mock(TicketRepository.class), mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE,
                new RegisterForEventRequest(List.of(new TeamMemberRequest("Lead again", "RAVI@example.test")))));

        assertEquals("DUPLICATE_MEMBER", error.getCode());
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void teamMemberWithAnotherActiveRegistrationIsRejected() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event(EventStatus.PUBLISHED)));
        when(users.findById(7L)).thenReturn(Optional.of(user()));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(false);
        User existingAttendee = User.builder().id(55L).email("member@example.test").build();
        when(users.findByEmail("member@example.test")).thenReturn(Optional.of(existingAttendee));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(55L), eq(5L), anyCollection())).thenReturn(true);

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations, users,
                mock(TicketRepository.class), mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE,
                new RegisterForEventRequest(List.of(new TeamMemberRequest("Member", "member@example.test")))));

        assertEquals("DUPLICATE_MEMBER", error.getCode());
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void teamMemberWithAnActiveTicketIsRejected() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        UserRepository users = mock(UserRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event(EventStatus.PUBLISHED)));
        when(users.findById(7L)).thenReturn(Optional.of(user()));
        when(registrations.existsByUserIdAndEventIdAndStatusIn(eq(7L), eq(5L), anyCollection())).thenReturn(false);
        when(users.findByEmail("member@example.test")).thenReturn(Optional.empty());
        when(tickets.countActiveTicketEmails(eq(5L), anyList(), anyList())).thenReturn(1L);

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations, users,
                tickets, mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE,
                new RegisterForEventRequest(List.of(new TeamMemberRequest("Member", "member@example.test")))));

        assertEquals("DUPLICATE_MEMBER", error.getCode());
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void registrationAtTheExactStartInstantIsRejected() {
        EventRepository eventRepo = mock(EventRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        event.setEventDateTime(CLOCK.instant());
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo,
                mock(RegistrationRepository.class), mock(UserRepository.class), mock(TicketRepository.class),
                mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE, new RegisterForEventRequest(null)));

        assertEquals("EVENT_ALREADY_STARTED", error.getCode());
    }

    @Test
    void registrationAfterTheStartInstantIsRejected() {
        EventRepository eventRepo = mock(EventRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        event.setEventDateTime(CLOCK.instant().minusNanos(1));
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(event));

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo,
                mock(RegistrationRepository.class), mock(UserRepository.class), mock(TicketRepository.class),
                mock(WaitlistService.class)).register(5L, 7L, Role.ATTENDEE, new RegisterForEventRequest(null)));

        assertEquals("EVENT_ALREADY_STARTED", error.getCode());
    }

    @Test
    void repeatedCancellationReturnsCurrentStateWithoutRepeatingSideEffects() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        Registration cancelled = registration(RegistrationStatus.CANCELLED);
        when(registrations.findById(19L)).thenReturn(Optional.of(cancelled));
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(cancelled.getEvent()));
        when(registrations.findByIdForUpdate(19L)).thenReturn(Optional.of(cancelled));

        var result = service(eventRepo, registrations, mock(UserRepository.class), mock(TicketRepository.class),
                waitlist).cancel(19L, 7L, Role.ATTENDEE);

        assertEquals("CANCELLED", result.status());
        verify(registrations, never()).save(any());
        verifyNoInteractions(waitlist);
    }

    @Test
    void cancellationFailsWithoutChangingRegistrationWhenTicketWasUsed() {
        EventRepository eventRepo = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        Registration confirmed = registration(RegistrationStatus.CONFIRMED);
        Ticket used = new Ticket();
        used.setStatus(TicketStatus.USED);
        when(registrations.findById(19L)).thenReturn(Optional.of(confirmed));
        when(eventRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(confirmed.getEvent()));
        when(registrations.findByIdForUpdate(19L)).thenReturn(Optional.of(confirmed));
        when(tickets.findByRegistrationIdForUpdate(19L)).thenReturn(List.of(used));

        ApiException error = assertThrows(ApiException.class, () -> service(eventRepo, registrations,
                mock(UserRepository.class), tickets, waitlist).cancel(19L, 7L, Role.ATTENDEE));

        assertEquals("TICKET_ALREADY_USED", error.getCode());
        assertEquals(RegistrationStatus.CONFIRMED, confirmed.getStatus());
        verify(registrations, never()).save(any());
        verify(waitlist, never()).promoteWhilePossible(any());
    }

    private RegistrationService service(EventRepository eventRepo, RegistrationRepository registrations,
            UserRepository users, TicketRepository tickets, WaitlistService waitlist) {
        AppProperties props = new AppProperties("http://localhost",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5))),
                new AppProperties.Admin("", ""), List.of());
        return new RegistrationService(eventRepo, registrations, mock(TeamRegistrationRepository.class), users,
                tickets, waitlist, new RefundPolicy(CLOCK, props), props, new ObjectMapper(), CLOCK,
                mock(org.springframework.context.ApplicationEventPublisher.class));
    }

    private static Event event(EventStatus status) {
        Event event = new Event();
        event.setId(5L);
        event.setStatus(status);
        event.setSuppressed(false);
        event.setEventDateTime(CLOCK.instant().plus(Duration.ofDays(10)));
        event.setEndDate(CLOCK.instant().plus(Duration.ofDays(10)).plus(Duration.ofHours(2)));
        event.setMaxCapacity(10);
        event.setWaitlistCap(5);
        event.setTicketPrice(new BigDecimal("25.00"));
        return event;
    }

    private static User user() {
        return User.builder().id(7L).name("Ravi Rao").email("ravi@example.test").role(Role.ATTENDEE).build();
    }

    private static Registration registration(RegistrationStatus status) {
        Registration registration = new Registration();
        registration.setId(19L);
        registration.setStatus(status);
        registration.setUser(user());
        registration.setEvent(event(EventStatus.PUBLISHED));
        registration.setRegisteredAt(CLOCK.instant().minusSeconds(30));
        registration.setSeatCount(1);
        registration.setAmountPaid(new BigDecimal("25.00"));
        registration.setRefundAmount(BigDecimal.ZERO.setScale(2));
        registration.setRefundStatus(RefundStatus.NONE);
        return registration;
    }
}
