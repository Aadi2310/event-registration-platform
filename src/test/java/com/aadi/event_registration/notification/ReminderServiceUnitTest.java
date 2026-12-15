package com.aadi.event_registration.notification;

import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.ReminderDomainEvent;
import com.aadi.event_registration.notification.service.ReminderService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReminderServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void reminderMarksRegistrationBeforePublishingAndDoesNotRepeatIt() {
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        Registration registration = new Registration();
        registration.setId(19L);
        registration.setStatus(RegistrationStatus.CONFIRMED);
        registration.setEvent(new Event());
        when(registrations.findReminderBatch(CLOCK.instant(), CLOCK.instant().plusSeconds(86_400)))
                .thenAnswer(ignored -> registration.getReminderSentAt() == null ? List.of(registration) : List.of());

        ReminderService service = new ReminderService(registrations, events, CLOCK);
        assertEquals(1, service.processBatch());
        assertEquals(CLOCK.instant(), registration.getReminderSentAt());
        assertEquals(0, service.processBatch());

        verify(events, times(1)).publishEvent(new ReminderDomainEvent(19L));
        verify(registrations, times(1)).save(registration);
        verifyNoMoreInteractions(events);
    }
}
