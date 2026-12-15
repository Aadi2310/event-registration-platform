package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.RegistrationDomainEvent;
import com.aadi.event_registration.registration.service.ReminderDomainEvent;
import com.aadi.event_registration.event.service.EventRegistrationCancelled;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class RegistrationNotificationService {
    private final RegistrationRepository registrations;
    private final TicketRepository tickets;
    private final EmailDeliveryService delivery;
    private final AppProperties properties;

    public RegistrationNotificationService(RegistrationRepository registrations, TicketRepository tickets,
                                           EmailDeliveryService delivery, AppProperties properties) {
        this.registrations = registrations;
        this.tickets = tickets;
        this.delivery = delivery;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public void notify(RegistrationDomainEvent event) {
        Registration registration = registrations.findById(event.registrationId()).orElse(null);
        if (registration == null) return;
        var bookingEvent = registration.getEvent();
        if (event.type() == RegistrationDomainEvent.Type.WAITLIST_JOINED) {
            long ahead = registrations.countAhead(bookingEvent.getId(), RegistrationStatus.WAITLISTED,
                    registration.getRegisteredAt(), registration.getId());
            String link = properties.baseUrl() + "/api/events/" + bookingEvent.getId();
            delivery.dispatch(registration.getUser().getEmail(), "You joined the event waitlist", "waitlist-joined.html",
                    Map.of("eventTitle", bookingEvent.getTitle(), "position", ahead + 1,
                            "link", link, "plainText", "Your waitlist position is " + (ahead + 1) + ". " + link));
            return;
        }
        for (Ticket ticket : tickets.findByRegistrationId(registration.getId())) {
            boolean promoted = event.type() == RegistrationDomainEvent.Type.WAITLIST_PROMOTED;
            String subject = promoted ? "Your event registration was confirmed" : "Your event ticket is confirmed";
            boolean lead = ticket.getHolderEmail().equalsIgnoreCase(registration.getUser().getEmail());
            String template = lead
                    ? (promoted ? "waitlist-promoted.html" : "registration-confirmed.html")
                    : "team-ticket.html";
            String link = properties.baseUrl() + "/api/tickets/" + ticket.getToken();
            delivery.dispatch(ticket.getHolderEmail(), subject, template,
                    Map.of("eventTitle", bookingEvent.getTitle(), "holderName", ticket.getHolderName(),
                            "link", link, "plainText", "Your ticket for " + bookingEvent.getTitle() + ": " + link));
        }
    }

    @Transactional(readOnly = true)
    public void notifyReminder(ReminderDomainEvent event) {
        Registration registration = registrations.findById(event.registrationId()).orElse(null);
        if (registration == null || registration.getStatus() != RegistrationStatus.CONFIRMED) return;
        for (Ticket ticket : tickets.findByRegistrationId(registration.getId())) {
            String link = properties.baseUrl() + "/api/tickets/" + ticket.getToken();
            delivery.dispatch(ticket.getHolderEmail(), "Your event is tomorrow", "reminder-24h.html",
                    Map.of("eventTitle", registration.getEvent().getTitle(), "holderName", ticket.getHolderName(),
                            "link", link, "plainText", "Reminder: " + registration.getEvent().getTitle() + " is coming up. " + link));
        }
    }

    @Transactional(readOnly = true)
    public void notifyEventCancelled(EventRegistrationCancelled event) {
        Registration registration = registrations.findById(event.registrationId()).orElse(null);
        if (registration == null) return;
        String link = properties.baseUrl() + "/api/events/" + registration.getEvent().getId();
        delivery.dispatch(registration.getUser().getEmail(), "Event cancelled: " + registration.getEvent().getTitle(),
                "event-cancelled.html", Map.of("eventTitle", registration.getEvent().getTitle(),
                        "refundAmount", registration.getRefundAmount().toPlainString(), "link", link,
                        "plainText", "The event was cancelled. Refund: " + registration.getRefundAmount().toPlainString()));
    }
}
