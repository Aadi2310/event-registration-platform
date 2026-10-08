package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.dto.response.EventCancellationResponse;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class EventCancellationService {
    private final EventRepository events;
    private final ApplicationEventPublisher eventPublisher;
    private final EventCancellationChunkService chunks;
    private final Clock clock;

    public EventCancellationService(EventRepository events, ApplicationEventPublisher eventPublisher,
                                    EventCancellationChunkService chunks, Clock clock) {
        this.events = events;
        this.eventPublisher = eventPublisher;
        this.chunks = chunks;
        this.clock = clock;
    }

    @Transactional
    public EventCancellationResponse start(Long eventId, Long callerId, Role role, String reason) {
        Event event = events.findByIdForUpdate(eventId).orElseThrow(() -> notFound());
        if (role != Role.ADMIN && !event.getOrganiser().getId().equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_EVENT_OWNER", "You do not own this event");
        }
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION", "Only published events can be cancelled");
        }
        event.setStatus(EventStatus.CANCELLED);
        event.setRefundEligible(true);
        event.setCancellationReason(reason.trim());
        event.setCancellationProcessedAt(null);
        event.setUpdatedAt(clock.instant());
        events.save(event);
        eventPublisher.publishEvent(new EventCancellationRequested(eventId));
        return new EventCancellationResponse(eventId, EventStatus.CANCELLED.name(), true);
    }

    public void process(Long eventId) {
        long cursor = 0;
        while (true) {
            EventCancellationChunkService.Result result = chunks.process(eventId, cursor);
            if (result.done()) return;
            cursor = result.cursor();
        }
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found");
    }
}
