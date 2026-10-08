package com.aadi.event_registration.ticketing.service;

import com.aadi.event_registration.ticketing.dto.TicketView;

public interface TicketDocumentGenerator {
    byte[] generate(TicketView ticketView);
}
