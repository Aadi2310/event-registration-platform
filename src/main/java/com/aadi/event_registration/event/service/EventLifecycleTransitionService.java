package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.repository.EventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class EventLifecycleTransitionService {
    private final EventRepository events;

    public EventLifecycleTransitionService(EventRepository events) {
        this.events = events;
    }

    @Transactional
    public void start(Long eventId, Instant now) {
        var event = events.findByIdForUpdate(eventId).orElse(null);
        if (event == null || event.getStatus() != EventStatus.PUBLISHED || event.getEventDateTime().isAfter(now)) return;
        event.setStatus(EventStatus.ONGOING);
        event.setUpdatedAt(now);
        events.save(event);
        events.expireWaitlistAtStart(eventId, now);
    }

    @Transactional
    public void complete(Long eventId, Instant now) {
        var event = events.findByIdForUpdate(eventId).orElse(null);
        if (event == null || event.getStatus() != EventStatus.ONGOING || event.getEndDate().isAfter(now)) return;
        event.setStatus(EventStatus.COMPLETED);
        event.setUpdatedAt(now);
        events.save(event);
    }
}
