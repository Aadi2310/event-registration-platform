package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.event.dto.response.EventCancellationResponse;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.audit.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class AdminEventCommandService {
    private final EventService events;
    private final EventCancellationService cancellations;
    private final AuditLogService audit;

    public AdminEventCommandService(EventService events, EventCancellationService cancellations,
                                    AuditLogService audit) {
        this.events = events;
        this.cancellations = cancellations;
        this.audit = audit;
    }

    @Transactional
    public EventResponse feature(Long eventId, boolean featured, Long adminId) {
        EventResponse response = events.setFeatured(eventId, featured);
        audit.record(adminId, featured ? "EVENT_FEATURED" : "EVENT_UNFEATURED", "EVENT", eventId, Map.of());
        return response;
    }

    @Transactional
    public EventResponse suppress(Long eventId, boolean suppressed, Long adminId) {
        EventResponse response = events.setSuppressed(eventId, suppressed);
        audit.record(adminId, suppressed ? "EVENT_SUPPRESSED" : "EVENT_UNSUPPRESSED", "EVENT", eventId, Map.of());
        return response;
    }

    @Transactional
    public EventCancellationResponse cancel(Long eventId, Long adminId, Role role, String reason) {
        EventCancellationResponse response = cancellations.start(eventId, adminId, role, reason);
        audit.record(adminId, "EVENT_CANCELLATION_STARTED", "EVENT", eventId, Map.of("reason", reason));
        return response;
    }

    @Transactional
    public EventResponse approve(Long eventId, Long adminId) {
        EventResponse response = events.approve(eventId, adminId);
        audit.record(adminId, "EVENT_APPROVED", "EVENT", eventId, Map.of());
        return response;
    }

    @Transactional
    public EventResponse reject(Long eventId, Long adminId, String reason) {
        EventResponse response = events.reject(eventId, adminId, reason);
        audit.record(adminId, "EVENT_REJECTED", "EVENT", eventId, Map.of("reason", reason));
        return response;
    }

    @Transactional
    public EventResponse flag(Long eventId, Long adminId, String reason) {
        EventResponse response = events.flag(eventId, adminId, reason);
        audit.record(adminId, "EVENT_FLAGGED", "EVENT", eventId, Map.of("reason", reason.trim()));
        return response;
    }

    @Transactional
    public EventResponse clearFlag(Long eventId, Long adminId) {
        EventResponse response = events.clearFlag(eventId);
        audit.record(adminId, "EVENT_FLAG_CLEARED", "EVENT", eventId, Map.of());
        return response;
    }
}
