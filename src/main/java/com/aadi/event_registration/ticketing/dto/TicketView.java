package com.aadi.event_registration.ticketing.dto;

import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;

import java.time.Instant;

public record TicketView(String token, String qrPayload, TicketStatus status, String holderName,
                         String holderEmail, EventView event, Instant issuedAt, Instant usedAt) {
    public record EventView(Long id, String title, String venue, Instant eventDate, Instant endDate) {
        static EventView from(Event event) {
            return new EventView(event.getId(), event.getTitle(), event.getVenue(), event.getEventDateTime(), event.getEndDate());
        }
    }

    public static TicketView from(Ticket ticket) {
        return new TicketView(ticket.getToken(), ticket.getToken(), ticket.getStatus(), ticket.getHolderName(),
                ticket.getHolderEmail(), EventView.from(ticket.getRegistration().getEvent()), ticket.getIssuedAt(), ticket.getUsedAt());
    }
}
