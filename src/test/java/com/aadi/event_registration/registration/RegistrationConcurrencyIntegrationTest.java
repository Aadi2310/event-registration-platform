package com.aadi.event_registration.registration;

import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.registration.dto.RegisterForEventRequest;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.RegistrationService;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RegistrationConcurrencyIntegrationTest extends IntegrationTestBase {
    @Autowired private RegistrationService registrations;
    @Autowired private EventRepository events;
    @Autowired private UserRepository users;
    @Autowired private RegistrationRepository registrationRepository;
    @Autowired private TicketRepository tickets;
    @Autowired private Clock clock;

    @Test
    void concurrentCallsFromOneAttendeeCreateExactlyOneActiveRegistration() throws Exception {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 20, 5, 1);
        Long attendeeId = scenario.attendeeIds().getFirst();

        List<Attempt> attempts = runTogether(10,
                () -> register(scenario.eventId(), attendeeId));

        assertEquals(1, attempts.stream().filter(Attempt::succeeded).count());
        assertEquals(9, attempts.stream().filter(result -> "ALREADY_REGISTERED".equals(result.code())).count());
        assertEquals(1, registrationRepository.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.CONFIRMED));
        assertEquals(0, registrationRepository.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.WAITLISTED));
        var saved = registrationRepository.findByEventId(scenario.eventId(),
                org.springframework.data.domain.PageRequest.of(0, 20)).getContent();
        assertEquals(1, saved.size());
        assertEquals(1, tickets.findByRegistrationId(saved.getFirst().getId()).size());
    }

    @Test
    void fiftyConcurrentAttendeesRespectCapacityAndWaitlistLimits() throws Exception {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 10, 5, 50);
        List<Callable<Attempt>> operations = scenario.attendeeIds().stream()
                .map(userId -> (Callable<Attempt>) () -> register(scenario.eventId(), userId))
                .toList();

        List<Attempt> attempts = runTogether(operations);

        assertEquals(10, attempts.stream().filter(result -> result.succeeded()
                && "CONFIRMED".equals(result.code())).count());
        assertEquals(5, attempts.stream().filter(result -> result.succeeded()
                && "WAITLISTED".equals(result.code())).count());
        assertEquals(35, attempts.stream().filter(result -> "EVENT_FULL".equals(result.code())).count());
        assertEquals(10, registrationRepository.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.CONFIRMED));
        assertEquals(5, registrationRepository.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.WAITLISTED));
        assertEquals(10L, events.countConfirmedSeats(scenario.eventId()));

        var stored = registrationRepository.findByEventId(scenario.eventId(),
                org.springframework.data.domain.PageRequest.of(0, 100)).getContent();
        assertEquals(15, stored.size());
        assertEquals(10, stored.stream().filter(registration -> registration.getStatus() == RegistrationStatus.CONFIRMED)
                .mapToInt(registration -> tickets.findByRegistrationId(registration.getId()).size()).sum());
    }

    private Attempt register(Long eventId, Long userId) {
        try {
            var result = registrations.register(eventId, userId, Role.ATTENDEE, new RegisterForEventRequest(null));
            return new Attempt(true, result.status());
        } catch (ApiException failure) {
            return new Attempt(false, failure.getCode());
        }
    }

    private static List<Attempt> runTogether(int workers, Callable<Attempt> operation) throws Exception {
        return runTogether(java.util.Collections.nCopies(workers, operation));
    }

    private static List<Attempt> runTogether(List<Callable<Attempt>> operations) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(operations.size());
        CountDownLatch ready = new CountDownLatch(operations.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Attempt>> futures = new ArrayList<>(operations.size());
        try {
            for (Callable<Attempt> operation : operations) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start gate timed out");
                    return operation.call();
                }));
            }
            boolean allReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(allReady, "All workers must be ready before registration starts");
            List<Attempt> results = new ArrayList<>(operations.size());
            for (Future<Attempt> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
            return results;
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS), "Registration workers should terminate");
        }
    }

    private record Attempt(boolean succeeded, String code) {}
}
