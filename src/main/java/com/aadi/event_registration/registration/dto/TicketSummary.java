package com.aadi.event_registration.registration.dto;

import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;

public record TicketSummary(String token, String holderName, String holderEmail, TicketStatus status) {
    public static TicketSummary from(Ticket ticket) {
        return new TicketSummary(ticket.getToken(), ticket.getHolderName(), ticket.getHolderEmail(), ticket.getStatus());
    }
}
