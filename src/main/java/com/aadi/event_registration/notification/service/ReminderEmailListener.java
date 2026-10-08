package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.registration.service.ReminderDomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReminderEmailListener {
    private final RegistrationNotificationService notifications;

    public ReminderEmailListener(RegistrationNotificationService notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(ReminderDomainEvent event) {
        notifications.notifyReminder(event);
    }
}
