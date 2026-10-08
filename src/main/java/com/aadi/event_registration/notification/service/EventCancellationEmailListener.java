package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.event.service.EventRegistrationCancelled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EventCancellationEmailListener {
    private final RegistrationNotificationService notifications;

    public EventCancellationEmailListener(RegistrationNotificationService notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(EventRegistrationCancelled event) {
        notifications.notifyEventCancelled(event);
    }
}
