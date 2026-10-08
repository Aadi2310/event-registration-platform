package com.aadi.event_registration.event.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EventCancellationListener {
    private static final Logger log = LoggerFactory.getLogger(EventCancellationListener.class);
    private final TaskExecutor cancellationExecutor;
    private final EventCancellationService cancellationService;

    public EventCancellationListener(@org.springframework.beans.factory.annotation.Qualifier("cancellationExecutor") TaskExecutor cancellationExecutor,
                                     EventCancellationService cancellationService) {
        this.cancellationExecutor = cancellationExecutor;
        this.cancellationService = cancellationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(EventCancellationRequested event) {
        try {
            cancellationExecutor.execute(() -> cancellationService.process(event.eventId()));
        } catch (RuntimeException rejected) {
            log.warn("Cancellation task deferred to sweeper eventId={}", event.eventId());
        }
    }
}
