package com.aadi.event_registration.ticketing;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.aadi.event_registration.ticketing.service.TicketService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TicketCheckInUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void checkInClaimsTicketAtomically() {
        TicketRepository tickets = mock(TicketRepository.class);
        EntityManager entityManager = mock(EntityManager.class);
        Ticket ticket = ticket(TicketStatus.CONFIRMED, EventStatus.ONGOING,
                CLOCK.instant().minus(Duration.ofHours(1)), CLOCK.instant().plus(Duration.ofHours(1)));
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket));
        when(entityManager.getReference(User.class, 33L)).thenReturn(User.builder().id(33L).build());
        when(tickets.claimForCheckIn(eq(6L), eq(TicketStatus.CONFIRMED), eq(TicketStatus.USED),
                eq(CLOCK.instant()), any(User.class))).thenReturn(1);

        var response = service(tickets, entityManager).checkIn("ticket-token", 33L, Role.ADMIN);

        assertEquals("CHECKED_IN", response.result());
        assertEquals(CLOCK.instant(), response.checkedInAt());
        verify(tickets).claimForCheckIn(eq(6L), eq(TicketStatus.CONFIRMED), eq(TicketStatus.USED),
                eq(CLOCK.instant()), any(User.class));
    }

    @Test
    void alreadyUsedTicketIsIdempotentOutsideWindow() {
        TicketRepository tickets = mock(TicketRepository.class);
        Ticket ticket = ticket(TicketStatus.USED, EventStatus.COMPLETED,
                CLOCK.instant().minus(Duration.ofDays(2)), CLOCK.instant().minus(Duration.ofDays(1)));
        ticket.setUsedAt(Instant.parse("2026-10-05T09:00:00Z"));
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket));

        var response = service(tickets, mock(EntityManager.class)).checkIn("ticket-token", 33L, Role.ADMIN);

        assertEquals("ALREADY_CHECKED_IN", response.result());
        assertEquals(ticket.getUsedAt(), response.checkedInAt());
        verify(tickets, never()).claimForCheckIn(anyLong(), any(), any(), any(), any());
    }

    @Test
    void cancelledTicketIsRejected() {
        TicketRepository tickets = mock(TicketRepository.class);
        Ticket ticket = ticket(TicketStatus.CANCELLED, EventStatus.PUBLISHED,
                CLOCK.instant().minusSeconds(60), CLOCK.instant().plusSeconds(60));
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket));

        ApiException error = assertThrows(ApiException.class,
                () -> service(tickets, mock(EntityManager.class)).checkIn("ticket-token", 33L, Role.ADMIN));

        assertEquals("TICKET_CANCELLED", error.getCode());
    }

    @Test
    void checkInWindowIncludesItsExactStartAndEndBoundaries() {
        TicketRepository tickets = mock(TicketRepository.class);
        EntityManager entityManager = mock(EntityManager.class);
        Ticket ticket = ticket(TicketStatus.CONFIRMED, EventStatus.PUBLISHED,
                CLOCK.instant().plus(Duration.ofHours(2)), CLOCK.instant());
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket));
        when(entityManager.getReference(User.class, 33L)).thenReturn(User.builder().id(33L).build());
        when(tickets.claimForCheckIn(eq(6L), eq(TicketStatus.CONFIRMED), eq(TicketStatus.USED),
                eq(CLOCK.instant()), any(User.class))).thenReturn(1);

        var response = service(tickets, entityManager).checkIn("ticket-token", 33L, Role.ADMIN);

        assertEquals("CHECKED_IN", response.result());
    }

    @Test
    void confirmedTicketOutsideCheckInWindowIsRejected() {
        TicketRepository tickets = mock(TicketRepository.class);
        Ticket ticket = ticket(TicketStatus.CONFIRMED, EventStatus.PUBLISHED,
                CLOCK.instant().plus(Duration.ofHours(3)), CLOCK.instant().plus(Duration.ofHours(5)));
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket));

        ApiException error = assertThrows(ApiException.class,
                () -> service(tickets, mock(EntityManager.class)).checkIn("ticket-token", 33L, Role.ADMIN));

        assertEquals("CHECKIN_WINDOW_CLOSED", error.getCode());
        verify(tickets, never()).claimForCheckIn(anyLong(), any(), any(), any(), any());
    }

    @Test
    void organiserWhoDoesNotOwnEventCannotCheckInTicket() {
        TicketRepository tickets = mock(TicketRepository.class);
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket(TicketStatus.CONFIRMED,
                EventStatus.ONGOING, CLOCK.instant().minusSeconds(60), CLOCK.instant().plusSeconds(60))));

        ApiException error = assertThrows(ApiException.class,
                () -> service(tickets, mock(EntityManager.class)).checkIn("ticket-token", 33L, Role.ORGANISER));

        assertEquals("NOT_EVENT_OWNER", error.getCode());
    }

    @Test
    void ticketReadAllowsBookingOwnerEventOwnerAndAdminOnly() {
        TicketRepository tickets = mock(TicketRepository.class);
        Ticket ticket = ticket(TicketStatus.CONFIRMED, EventStatus.PUBLISHED,
                CLOCK.instant().plus(Duration.ofHours(1)), CLOCK.instant().plus(Duration.ofHours(2)));
        ticket.setHolderEmail("holder@example.test");
        ticket.getRegistration().getEvent().setTitle("Meetup");
        ticket.getRegistration().getEvent().setVenue("Hall");
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(ticket));
        TicketService service = service(tickets, mock(EntityManager.class));

        assertEquals("Meetup", service.get("ticket-token", 12L, Role.ATTENDEE).event().title());
        assertEquals(TicketStatus.CONFIRMED, service.get("ticket-token", 9L, Role.ORGANISER).status());
        assertEquals("ticket-token", service.get("ticket-token", 99L, Role.ADMIN).qrPayload());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.get("ticket-token", 99L, Role.ATTENDEE)).getCode());
        when(tickets.findByToken("missing")).thenReturn(Optional.empty());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.get("missing", 12L, Role.ATTENDEE)).getCode());
    }

    @Test
    void lostCheckInClaimRereadsAndReturnsTheOriginalUsedTimestamp() {
        TicketRepository tickets = mock(TicketRepository.class);
        EntityManager entityManager = mock(EntityManager.class);
        Ticket initial = ticket(TicketStatus.CONFIRMED, EventStatus.ONGOING,
                CLOCK.instant().minusSeconds(60), CLOCK.instant().plusSeconds(60));
        Ticket winner = ticket(TicketStatus.USED, EventStatus.ONGOING,
                CLOCK.instant().minusSeconds(60), CLOCK.instant().plusSeconds(60));
        winner.setUsedAt(CLOCK.instant().minusSeconds(4));
        when(tickets.findByToken("ticket-token")).thenReturn(Optional.of(initial), Optional.of(winner));
        when(entityManager.getReference(User.class, 33L)).thenReturn(User.builder().id(33L).build());
        when(tickets.claimForCheckIn(anyLong(), eq(TicketStatus.CONFIRMED), eq(TicketStatus.USED),
                eq(CLOCK.instant()), any(User.class))).thenReturn(0);

        var response = service(tickets, entityManager).checkIn("ticket-token", 33L, Role.ADMIN);

        assertEquals("ALREADY_CHECKED_IN", response.result());
        assertEquals(winner.getUsedAt(), response.checkedInAt());
        verify(entityManager).clear();
    }

    private TicketService service(TicketRepository tickets, EntityManager entityManager) {
        AppProperties properties = new AppProperties("http://localhost",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5))),
                new AppProperties.Admin("", ""), List.of());
        return new TicketService(tickets, entityManager, properties, CLOCK);
    }

    private static Ticket ticket(TicketStatus ticketStatus, EventStatus eventStatus, Instant start, Instant end) {
        User owner = User.builder().id(9L).name("Owner").email("owner@example.test").build();
        Event event = new Event();
        event.setId(5L);
        event.setTitle("Event");
        event.setVenue("Venue");
        event.setStatus(eventStatus);
        event.setEventDateTime(start);
        event.setEndDate(end);
        event.setOrganiser(owner);
        Registration registration = new Registration();
        registration.setId(4L);
        registration.setEvent(event);
        registration.setUser(User.builder().id(12L).build());
        Ticket ticket = new Ticket();
        ticket.setId(6L);
        ticket.setToken("ticket-token");
        ticket.setHolderName("Ticket holder");
        ticket.setRegistration(registration);
        ticket.setStatus(ticketStatus);
        return ticket;
    }
}
