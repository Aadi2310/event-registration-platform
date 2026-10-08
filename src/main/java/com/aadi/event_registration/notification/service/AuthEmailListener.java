package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.auth.service.AuthEmailEvent;
import com.aadi.event_registration.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
public class AuthEmailListener {
    private final EmailDeliveryService delivery;
    private final AppProperties properties;

    public AuthEmailListener(EmailDeliveryService delivery, AppProperties properties) {
        this.delivery = delivery;
        this.properties = properties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(AuthEmailEvent event) {
        String plain = "Open this link to continue: " + event.link();
        delivery.dispatch(event.recipient(), event.subject(), event.template(),
                Map.of("link", event.link(), "plainText", plain));
    }
}
