package com.aadi.event_registration.event.service;

import com.aadi.event_registration.common.util.RedisJobLock;
import com.aadi.event_registration.event.repository.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

@Component
public class EventCancellationSweeper {
    private static final Logger log = LoggerFactory.getLogger(EventCancellationSweeper.class);
    private final EventRepository events;
    private final EventCancellationService cancellationService;
    private final RedisJobLock lock;
    private final Clock clock;

    public EventCancellationSweeper(EventRepository events, EventCancellationService cancellationService,
                                   RedisJobLock lock, Clock clock) {
        this.events = events;
        this.cancellationService = cancellationService;
        this.lock = lock;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 300_000)
    public void resumeIncomplete() {
        try {
            lock.run("event-cancellation-sweeper", Duration.ofMinutes(5), () -> {
                for (Long eventId : events.findUnprocessedCancellationIds(clock.instant().minus(Duration.ofMinutes(2)))) {
                    cancellationService.process(eventId);
                }
            });
        } catch (RuntimeException failure) {
            log.warn("Event cancellation sweeper failed ({})", failure.getClass().getSimpleName());
        }
    }
}
