package com.aadi.event_registration.ticketing.service;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.ticketing.dto.CheckInResponse;
import com.aadi.event_registration.ticketing.dto.TicketView;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class TicketService {
    private static final Logger log = LoggerFactory.getLogger(TicketService.class);
    private final TicketRepository tickets;
    private final EntityManager entityManager;
    private final AppProperties properties;
    private final Clock clock;

    public TicketService(TicketRepository tickets, EntityManager entityManager, AppProperties properties, Clock clock) {
        this.tickets = tickets;
        this.entityManager = entityManager;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TicketView get(String token, Long userId, Role role) {
        Ticket ticket = tickets.findByToken(token).orElseThrow(TicketService::notFound);
        Registration registration = ticket.getRegistration();
        boolean permitted = role == Role.ADMIN || registration.getUser().getId().equals(userId)
                || (role == Role.ORGANISER && registration.getEvent().getOrganiser().getId().equals(userId));
        if (!permitted) throw notFound();
        return TicketView.from(ticket);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CheckInResponse checkIn(String token, Long userId, Role role) {
        Ticket ticket = tickets.findByToken(token).orElseThrow(TicketService::notFound);
        Registration registration = ticket.getRegistration();
        var event = registration.getEvent();
        if (role != Role.ADMIN && role != Role.ORGANISER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only event organisers and admins can check in tickets");
        }
        if (role == Role.ORGANISER && !event.getOrganiser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_EVENT_OWNER", "You do not own this event");
        }
        if (ticket.getStatus() == TicketStatus.USED) {
            return new CheckInResponse("ALREADY_CHECKED_IN", ticket.getHolderName(), ticket.getUsedAt());
        }
        if (ticket.getStatus() == TicketStatus.CANCELLED) {
            throw conflict("TICKET_CANCELLED", "Ticket has been cancelled");
        }
        Instant now = clock.instant();
        if (event.getStatus() != EventStatus.PUBLISHED && event.getStatus() != EventStatus.ONGOING) {
            throw conflict("EVENT_NOT_OPEN", "Event is not open for check-in");
        }
        Instant opensAt = event.getEventDateTime().minus(properties.checkin().opensBefore());
        if (now.isBefore(opensAt) || now.isAfter(event.getEndDate())) {
            throw conflict("CHECKIN_WINDOW_CLOSED", "Check-in is outside the allowed window");
        }
        User checker = entityManager.getReference(User.class, userId);
        int claimed = tickets.claimForCheckIn(ticket.getId(), TicketStatus.CONFIRMED, TicketStatus.USED, now, checker);
        if (claimed == 1) {
            log.info("Ticket checked in id={} eventId={}", ticket.getId(), event.getId());
            return new CheckInResponse("CHECKED_IN", ticket.getHolderName(), now);
        }
        entityManager.clear();
        Ticket current = tickets.findByToken(token).orElseThrow(TicketService::notFound);
        if (current.getStatus() == TicketStatus.USED) {
            return new CheckInResponse("ALREADY_CHECKED_IN", current.getHolderName(), current.getUsedAt());
        }
        if (current.getStatus() == TicketStatus.CANCELLED) throw conflict("TICKET_CANCELLED", "Ticket has been cancelled");
        throw conflict("TICKET_CANCELLED", "Ticket is no longer available for check-in");
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ticket not found");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
