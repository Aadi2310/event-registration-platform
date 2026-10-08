package com.aadi.event_registration.waitlist;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.repository.TeamRegistrationRepository;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.aadi.event_registration.waitlist.service.WaitlistService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WaitlistPromotionUnitTest {
    @Test
    void freedSeatPromotesFirstFittingRegistrationAndIssuesTicket() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TeamRegistrationRepository teams = mock(TeamRegistrationRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        Registration waiting = new Registration();
        waiting.setId(42L);
        waiting.setStatus(RegistrationStatus.WAITLISTED);
        waiting.setSeatCount(1);
        User lead = User.builder().id(3L).name("Attendee").email("attendee@example.test").build();
        waiting.setUser(lead);
        Event event = new Event();
        event.setId(5L);
        event.setMaxCapacity(1);
        event.setTicketPrice(new BigDecimal("12.50"));
        when(registrations.sumSeatsByEventAndStatus(5L, RegistrationStatus.CONFIRMED)).thenReturn(0L, 1L);
        when(registrations.findPromotable(eq(5L), eq(RegistrationStatus.WAITLISTED), anyInt(), any()))
                .thenReturn(List.of(waiting), List.of());
        when(teams.findByRegistrationId(42L)).thenReturn(Optional.empty());
        when(tickets.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        WaitlistService service = new WaitlistService(registrations, teams, tickets, new ObjectMapper(), clock,
                mock(org.springframework.context.ApplicationEventPublisher.class));
        List<Long> promoted = service.promoteWhilePossible(event);

        assertEquals(List.of(42L), promoted);
        assertEquals(RegistrationStatus.CONFIRMED, waiting.getStatus());
        assertEquals(new BigDecimal("12.50"), waiting.getAmountPaid());
        verify(tickets).saveAll(argThat(list -> ((List<Ticket>) list).size() == 1));
    }
}
