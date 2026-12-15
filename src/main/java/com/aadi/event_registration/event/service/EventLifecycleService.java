package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.repository.EventRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class EventLifecycleService {
    private final EventRepository events;
    private final EventLifecycleTransitionService transitions;
    private final Clock clock;

    public EventLifecycleService(EventRepository events, EventLifecycleTransitionService transitions, Clock clock) {
        this.events = events;
        this.transitions = transitions;
        this.clock = clock;
    }

    public void advanceDueEvents() {
        var now = clock.instant();
        for (Long eventId : events.findDueStartIds(EventStatus.PUBLISHED, now)) transitions.start(eventId, now);
        for (Long eventId : events.findDueCompletionIds(EventStatus.ONGOING, now)) transitions.complete(eventId, now);
    }
}
