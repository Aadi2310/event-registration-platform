package com.aadi.event_registration.registration;

import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.notification.service.EmailDeliveryService;
import com.aadi.event_registration.registration.dto.RegisterForEventRequest;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.RegistrationService;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest
class RegistrationRollbackIntegrationTest extends IntegrationTestBase {
    @Autowired private RegistrationService registrations;
    @Autowired private EventRepository events;
    @Autowired private UserRepository users;
    @Autowired private RegistrationRepository registrationRepository;
    @Autowired private TicketRepository tickets;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private Clock clock;
    @SpyBean private EmailDeliveryService emailDelivery;

    @Test
    void rollbackAfterRegistrationLeavesNoStateAndSendsNoEmail() {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 2, 2, 1);
        Long attendeeId = scenario.attendeeIds().getFirst();
        long ticketCountBefore = tickets.count();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThrows(RollbackProbe.class, () -> transaction.executeWithoutResult(status -> {
            registrations.register(scenario.eventId(), attendeeId, Role.ATTENDEE, new RegisterForEventRequest(null));
            throw new RollbackProbe();
        }));

        assertEquals(0, registrationRepository.countByEventIdAndStatus(
                scenario.eventId(), RegistrationStatus.CONFIRMED));
        assertEquals(0, registrationRepository.countByEventIdAndStatus(
                scenario.eventId(), RegistrationStatus.WAITLISTED));
        assertEquals(ticketCountBefore, tickets.count());
        verify(emailDelivery, never()).dispatch(anyString(), anyString(), anyString(), anyMap());
    }

    private static final class RollbackProbe extends RuntimeException {}
}
