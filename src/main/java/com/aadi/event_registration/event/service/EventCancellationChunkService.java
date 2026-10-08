package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.registration.entity.CancelReason;
import com.aadi.event_registration.registration.entity.RefundStatus;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;

@Service
public class EventCancellationChunkService {
    public record Result(boolean done, long cursor) {}
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final TicketRepository tickets;
    private final ApplicationEventPublisher domainEvents;
    private final Clock clock;

    public EventCancellationChunkService(EventRepository events, RegistrationRepository registrations,
            TicketRepository tickets, ApplicationEventPublisher domainEvents, Clock clock) {
        this.events = events;
        this.registrations = registrations;
        this.tickets = tickets;
        this.domainEvents = domainEvents;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public Result process(Long eventId, long lastId) {
        Event event = events.findByIdForUpdateIncludingDeleted(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
        List<Registration> batch = registrations.findEventCancellationChunk(eventId, lastId);
        if (batch.isEmpty()) {
            event.setCancellationProcessedAt(clock.instant());
            event.setUpdatedAt(clock.instant());
            events.save(event);
            return new Result(true, lastId);
        }
        long cursor = lastId;
        for (Registration registration : batch) {
            cursor = Math.max(cursor, registration.getId());
            if (registration.getStatus() != RegistrationStatus.CONFIRMED
                    && registration.getStatus() != RegistrationStatus.WAITLISTED) continue;
            registration.setStatus(RegistrationStatus.CANCELLED);
            registration.setCancelReason(CancelReason.EVENT_CANCELLED);
            registration.setCancelledAt(clock.instant());
            if (registration.getAmountPaid().signum() > 0) {
                registration.setRefundAmount(registration.getAmountPaid().setScale(2, RoundingMode.HALF_UP));
                registration.setRefundStatus(RefundStatus.PENDING);
            } else {
                registration.setRefundAmount(java.math.BigDecimal.ZERO.setScale(2));
                registration.setRefundStatus(RefundStatus.NONE);
            }
            registrations.save(registration);
            for (var ticket : tickets.findByRegistrationIdForUpdate(registration.getId())) {
                if (ticket.getStatus() != TicketStatus.USED) ticket.setStatus(TicketStatus.CANCELLED);
            }
            domainEvents.publishEvent(new EventRegistrationCancelled(registration.getId()));
        }
        boolean done = batch.size() < 500;
        if (done) {
            event.setCancellationProcessedAt(clock.instant());
            event.setUpdatedAt(clock.instant());
            events.save(event);
        }
        return new Result(done, cursor);
    }
}
