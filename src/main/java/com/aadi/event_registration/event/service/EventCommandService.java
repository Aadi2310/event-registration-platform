package com.aadi.event_registration.event.service;

import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.event.dto.response.EventCancellationResponse;
import com.aadi.event_registration.event.dto.response.EventResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class EventCommandService {
    private final EventService events;
    private final EventCancellationService cancellations;
    private final AuditLogService audit;

    public EventCommandService(EventService events, EventCancellationService cancellations, AuditLogService audit) {
        this.events = events;
        this.cancellations = cancellations;
        this.audit = audit;
    }

    @Transactional
    public EventResponse submitForReview(Long eventId, Long organiserId) {
        EventResponse response = events.publish(eventId, organiserId);
        audit.record(organiserId, "EVENT_SUBMITTED_FOR_REVIEW", "EVENT", eventId, Map.of());
        return response;
    }

    @Transactional
    public EventCancellationResponse cancel(Long eventId, Long actorId, Role role, String reason) {
        EventCancellationResponse response = cancellations.start(eventId, actorId, role, reason);
        audit.record(actorId, "EVENT_CANCELLATION_STARTED", "EVENT", eventId, Map.of("reason", reason));
        return response;
    }
}
