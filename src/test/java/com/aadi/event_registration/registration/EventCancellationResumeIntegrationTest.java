package com.aadi.event_registration.registration;

import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.event.service.EventCancellationChunkService;
import com.aadi.event_registration.event.service.EventCancellationSweeper;
import com.aadi.event_registration.notification.service.RegistrationNotificationService;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.registration.entity.CancelReason;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.entity.RefundStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest
class EventCancellationResumeIntegrationTest extends IntegrationTestBase {
    @Autowired private EventRepository events;
    @Autowired private UserRepository users;
    @Autowired private RegistrationRepository registrations;
    @Autowired private EventCancellationChunkService chunks;
    @Autowired private EventCancellationSweeper sweeper;
    @Autowired private Clock clock;
    @MockBean private RegistrationNotificationService notifications;

    @Test
    void cancellationOfTwelveHundredBookingsResumesAfterAChunkFailure() {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 1200, 0, 1200);
        var event = events.findById(scenario.eventId()).orElseThrow();
        event.setStatus(EventStatus.CANCELLED);
        event.setUpdatedAt(clock.instant().minus(Duration.ofMinutes(3)));
        events.saveAndFlush(event);

        var attendees = users.findAllById(scenario.attendeeIds());
        var eventReference = events.getReferenceById(scenario.eventId());
        var batch = new ArrayList<Registration>(attendees.size());
        for (var attendee : attendees) {
            Registration registration = new Registration();
            registration.setUser(attendee);
            registration.setEvent(eventReference);
            registration.setStatus(RegistrationStatus.CONFIRMED);
            registration.setRegisteredAt(clock.instant().minus(Duration.ofDays(2)));
            registration.setConfirmedAt(clock.instant().minus(Duration.ofDays(2)));
            registration.setAmountPaid(new BigDecimal("10.00"));
            batch.add(registration);
        }
        registrations.saveAll(batch);
        registrations.flush();

        var firstChunk = chunks.process(scenario.eventId(), 0L);
        assertFalse(firstChunk.done());
        assertTrue(firstChunk.cursor() > 0);
        assertEquals(500, registrations.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.CANCELLED));

        sweeper.resumeIncomplete();

        var stored = registrations.findByEventId(scenario.eventId(),
                org.springframework.data.domain.PageRequest.of(0, 1200)).getContent();
        assertEquals(1200, stored.size());
        assertTrue(stored.stream().allMatch(registration -> registration.getStatus() == RegistrationStatus.CANCELLED));
        assertTrue(stored.stream().allMatch(registration -> registration.getCancelReason() == CancelReason.EVENT_CANCELLED));
        assertTrue(stored.stream().allMatch(registration -> registration.getRefundStatus() == RefundStatus.PENDING
                && new BigDecimal("10.00").compareTo(registration.getRefundAmount()) == 0));
        assertTrue(events.findById(scenario.eventId()).orElseThrow().getCancellationProcessedAt() != null);
        verify(notifications, times(1200)).notifyEventCancelled(any());
    }
}
