package com.aadi.event_registration.notification;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.notification.service.EmailDeliveryService;
import com.aadi.event_registration.notification.service.RegistrationNotificationService;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.RegistrationDomainEvent;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RegistrationNotificationServiceUnitTest {
    @Test
    void teamConfirmationUsesLeadAndIndividualMemberTemplates() {
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        EmailDeliveryService delivery = mock(EmailDeliveryService.class);
        Registration registration = new Registration();
        registration.setId(17L);
        registration.setStatus(RegistrationStatus.CONFIRMED);
        registration.setSeatCount(2);
        registration.setUser(User.builder().id(9L).name("Lead").email("lead@example.test").build());
        Event event = new Event();
        event.setId(4L);
        event.setTitle("Community meetup");
        registration.setEvent(event);
        when(registrations.findById(17L)).thenReturn(java.util.Optional.of(registration));
        when(tickets.findByRegistrationId(17L)).thenReturn(List.of(
                ticket(registration, "Lead", "lead@example.test", "lead-token"),
                ticket(registration, "Member", "member@example.test", "member-token")));

        RegistrationNotificationService service = new RegistrationNotificationService(registrations, tickets,
                delivery, properties());
        service.notify(new RegistrationDomainEvent(RegistrationDomainEvent.Type.REGISTRATION_CONFIRMED, 17L));

        verify(delivery).dispatch(eq("lead@example.test"), eq("Your event ticket is confirmed"),
                eq("registration-confirmed.html"), argThat(values -> values.get("link").equals(
                        "http://localhost:8080/api/tickets/lead-token")));
        verify(delivery).dispatch(eq("member@example.test"), eq("Your event ticket is confirmed"),
                eq("team-ticket.html"), argThat(values -> values.get("link").equals(
                        "http://localhost:8080/api/tickets/member-token")));
    }

    private static Ticket ticket(Registration registration, String name, String email, String token) {
        Ticket ticket = new Ticket();
        ticket.setRegistration(registration);
        ticket.setHolderName(name);
        ticket.setHolderEmail(email);
        ticket.setToken(token);
        return ticket;
    }

    private static AppProperties properties() {
        return new AppProperties("http://localhost:8080",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5))),
                new AppProperties.Admin("", ""), List.of());
    }
}
