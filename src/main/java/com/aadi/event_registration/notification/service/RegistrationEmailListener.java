package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.registration.service.RegistrationDomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RegistrationEmailListener {
    private final RegistrationNotificationService notifications;

    public RegistrationEmailListener(RegistrationNotificationService notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(RegistrationDomainEvent event) {
        notifications.notify(event);
    }
}
