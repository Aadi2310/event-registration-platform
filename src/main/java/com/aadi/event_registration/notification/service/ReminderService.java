package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.ReminderDomainEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

@Service
public class ReminderService {
    private final RegistrationRepository registrations;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReminderService(RegistrationRepository registrations, ApplicationEventPublisher events, Clock clock) {
        this.registrations = registrations;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public int processBatch() {
        var now = clock.instant();
        List<Registration> batch = registrations.findReminderBatch(now, now.plus(Duration.ofHours(24)));
        for (Registration registration : batch) {
            registration.setReminderSentAt(now);
            registrations.save(registration);
            events.publishEvent(new ReminderDomainEvent(registration.getId()));
        }
        return batch.size();
    }
}
