package com.aadi.event_registration.registration.dto;

import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.ticketing.entity.Ticket;

import java.math.BigDecimal;
import java.util.List;

public record RegistrationResponse(Long registrationId, Long eventId, String status, int seatCount,
                                   Integer waitlistPosition, BigDecimal amountPaid, List<TicketSummary> tickets) {
    public static RegistrationResponse from(Registration registration, List<Ticket> tickets, Integer position) {
        return new RegistrationResponse(registration.getId(), registration.getEvent().getId(),
                registration.getStatus().name(), registration.getSeatCount(), position,
                registration.getAmountPaid(), tickets.stream().map(TicketSummary::from).toList());
    }
}
