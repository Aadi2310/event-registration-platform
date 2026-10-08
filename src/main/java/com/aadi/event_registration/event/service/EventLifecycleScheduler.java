package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.util.RedisJobLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class EventLifecycleScheduler {
    private static final Logger log = LoggerFactory.getLogger(EventLifecycleScheduler.class);
    private final RedisJobLock jobLock;
    private final EventService eventService;

    public EventLifecycleScheduler(RedisJobLock jobLock, EventService eventService) {
        this.jobLock = jobLock;
        this.eventService = eventService;
    }

    @Scheduled(fixedDelay = 60_000)
    public void advanceEvents() {
        try {
            jobLock.run("event-lifecycle", Duration.ofMinutes(5), eventService::advanceLifecycle);
        } catch (RuntimeException failure) {
            log.warn("Event lifecycle job failed ({})", failure.getClass().getSimpleName());
        }
    }
}
