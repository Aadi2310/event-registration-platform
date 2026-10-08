package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.notification.entity.EmailRetry;
import com.aadi.event_registration.notification.repository.EmailRetryRepository;
import com.aadi.event_registration.notification.entity.EmailRetryStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;

@Service
public class EmailRetryService {
    private final EmailRetryRepository repository;
    private final AppProperties properties;
    private final Clock clock;
    private final ObjectProvider<EmailDeliveryService> deliveryProvider;

    public EmailRetryService(EmailRetryRepository repository, AppProperties properties, Clock clock,
                             ObjectProvider<EmailDeliveryService> deliveryProvider) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
        this.deliveryProvider = deliveryProvider;
    }

    @Transactional
    public void enqueue(String recipient, String subject, String body, Exception failure) {
        int backoff = properties.mail().retry().backoffMinutes().getFirst();
        enqueue(recipient, subject, body, 1, clock.instant().plusSeconds(backoff * 60L),
                failure.getClass().getSimpleName());
    }

    @Transactional
    public void enqueue(String recipient, String subject, String body, int attempts, Instant nextRetryAt, String error) {
        EmailRetry retry = new EmailRetry();
        retry.setRecipient(recipient);
        retry.setSubject(subject);
        retry.setBody(body);
        retry.setAttempts(attempts);
        retry.setNextRetryAt(nextRetryAt);
        retry.setStatus(com.aadi.event_registration.notification.entity.EmailRetryStatus.PENDING);
        retry.setLastError(error == null ? null : error.substring(0, Math.min(error.length(), 500)));
        retry.setCreatedAt(clock.instant());
        repository.save(retry);
    }

    @Transactional
    public int processDue() {
        List<EmailRetry> due = repository.findDueForUpdate(clock.instant());
        for (EmailRetry retry : due) {
            try {
                deliveryProvider.getObject().sendStored(retry.getRecipient(), retry.getSubject(), retry.getBody());
                retry.setStatus(EmailRetryStatus.SENT);
                retry.setLastError(null);
            } catch (Exception failure) {
                int attempts = retry.getAttempts() + 1;
                retry.setAttempts(attempts);
                retry.setLastError(failure.getClass().getSimpleName());
                if (attempts >= properties.mail().retry().maxAttempts()) {
                    retry.setStatus(EmailRetryStatus.FAILED);
                } else {
                    List<Integer> backoff = properties.mail().retry().backoffMinutes();
                    int index = Math.min(attempts - 1, backoff.size() - 1);
                    retry.setNextRetryAt(clock.instant().plusSeconds(backoff.get(index) * 60L));
                }
            }
        }
        return due.size();
    }
}
