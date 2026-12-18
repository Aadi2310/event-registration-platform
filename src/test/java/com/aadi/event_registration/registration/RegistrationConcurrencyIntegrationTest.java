package com.aadi.event_registration.registration;

import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.registration.dto.RegisterForEventRequest;
import com.aadi.event_registration.registration.dto.CancelRegistrationResponse;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.service.RegistrationService;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.ticketing.service.TicketService;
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
    @Autowired private TicketService ticketService;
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

    @Test
    void concurrentCancellationPromotesExactlyOneWaitlistedAttendee() throws Exception {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 1, 3, 4);
        Long eventId = scenario.eventId();
        List<Attempt> registrationsCreated = scenario.attendeeIds().stream()
                .map(userId -> register(eventId, userId))
                .toList();
        assertEquals(1, registrationsCreated.stream().filter(result -> "CONFIRMED".equals(result.code())).count());
        assertEquals(3, registrationsCreated.stream().filter(result -> "WAITLISTED".equals(result.code())).count());

        Registration confirmed = registrationRepository.findByEventId(eventId,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent().stream()
                .filter(registration -> registration.getStatus() == RegistrationStatus.CONFIRMED)
                .findFirst().orElseThrow();
        Long ownerId = confirmed.getUser().getId();
        List<CancelRegistrationResponse> outcomes = runTogether(2,
                () -> registrations.cancel(confirmed.getId(), ownerId, Role.ATTENDEE));

        assertEquals(2, outcomes.size());
        assertTrue(outcomes.stream().allMatch(result -> "CANCELLED".equals(result.status())));
        assertEquals(1, outcomes.stream().mapToLong(result -> result.promoted().size()).sum());
        assertEquals(1, registrationRepository.countByEventIdAndStatus(eventId, RegistrationStatus.CONFIRMED));
        assertEquals(2, registrationRepository.countByEventIdAndStatus(eventId, RegistrationStatus.WAITLISTED));
        assertEquals(1, outcomes.stream().flatMap(result -> result.promoted().stream()).distinct().count());
        assertEquals(1, tickets.findByRegistrationId(confirmed.getId()).stream()
                .filter(ticket -> ticket.getStatus() == com.aadi.event_registration.ticketing.entity.TicketStatus.CANCELLED)
                .count());
    }

    @Test
    void concurrentDifferentCancellationsPromoteWaitlistInFifoOrder() throws Exception {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 2, 5, 7);
        List<Attempt> created = scenario.attendeeIds().stream()
                .map(userId -> register(scenario.eventId(), userId)).toList();
        var stored = registrationRepository.findByEventId(scenario.eventId(),
                org.springframework.data.domain.PageRequest.of(0, 20)).getContent();
        List<Registration> confirmed = stored.stream()
                .filter(registration -> registration.getStatus() == RegistrationStatus.CONFIRMED)
                .sorted(java.util.Comparator.comparing(Registration::getId)).toList();
        List<Long> firstWaitlistedIds = stored.stream()
                .filter(registration -> registration.getStatus() == RegistrationStatus.WAITLISTED)
                .sorted(java.util.Comparator.comparing(Registration::getId)).limit(2)
                .map(Registration::getId).toList();
        assertEquals(2, confirmed.size());
        assertEquals(5, created.stream().filter(result -> "WAITLISTED".equals(result.code())).count());

        List<Callable<CancelRegistrationResponse>> cancellations = confirmed.stream()
                .map(registration -> (Callable<CancelRegistrationResponse>) () -> registrations.cancel(
                        registration.getId(), registration.getUser().getId(), Role.ATTENDEE))
                .toList();
        List<CancelRegistrationResponse> outcomes = runTogether(cancellations);

        assertEquals(2, outcomes.stream().mapToLong(result -> result.promoted().size()).sum());
        assertEquals(firstWaitlistedIds.stream().sorted().toList(), outcomes.stream()
                .flatMap(result -> result.promoted().stream()).sorted().toList());
        assertEquals(2, registrationRepository.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.CONFIRMED));
        assertEquals(3, registrationRepository.countByEventIdAndStatus(scenario.eventId(), RegistrationStatus.WAITLISTED));
    }

    @Test
    void twentyConcurrentCheckInsHaveOneWinnerAndPreserveItsTimestamp() throws Exception {
        var scenario = RegistrationConcurrencyFixture.create(events, users, clock, 1, 0, 1);
        Long attendeeId = scenario.attendeeIds().getFirst();
        register(scenario.eventId(), attendeeId);
        Registration registration = registrationRepository.findByEventId(scenario.eventId(),
                org.springframework.data.domain.PageRequest.of(0, 1)).getContent().getFirst();
        var ticket = tickets.findByRegistrationId(registration.getId()).getFirst();

        List<com.aadi.event_registration.ticketing.dto.CheckInResponse> results = runTogether(20,
                () -> ticketService.checkIn(ticket.getToken(), scenario.organiserId(), Role.ORGANISER));

        assertEquals(1, results.stream().filter(result -> "CHECKED_IN".equals(result.result())).count());
        assertEquals(19, results.stream().filter(result -> "ALREADY_CHECKED_IN".equals(result.result())).count());
        assertEquals(1, results.stream().map(com.aadi.event_registration.ticketing.dto.CheckInResponse::checkedInAt)
                .distinct().count());
        assertEquals(TicketStatus.USED, tickets.findById(ticket.getId()).orElseThrow().getStatus());
        assertEquals(clock.instant(), tickets.findById(ticket.getId()).orElseThrow().getUsedAt());
    }

    private Attempt register(Long eventId, Long userId) {
        try {
            var result = registrations.register(eventId, userId, Role.ATTENDEE, new RegisterForEventRequest(null));
            return new Attempt(true, result.status());
        } catch (ApiException failure) {
            return new Attempt(false, failure.getCode());
        }
    }

    private static <T> List<T> runTogether(List<Callable<T>> operations) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(operations.size());
        CountDownLatch ready = new CountDownLatch(operations.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>(operations.size());
        try {
            for (Callable<T> operation : operations) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start gate timed out");
                    return operation.call();
                }));
            }
            boolean allReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(allReady, "All workers must be ready before registration starts");
            List<T> results = new ArrayList<>(operations.size());
            for (Future<T> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
            return results;
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS), "Registration workers should terminate");
        }
    }

    private static <T> List<T> runTogether(int workers, Callable<T> operation) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>(workers);
        try {
            for (int i = 0; i < workers; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start gate timed out");
                    return operation.call();
                }));
            }
            boolean allReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(allReady, "All workers must be ready before cancellation starts");
            List<T> results = new ArrayList<>(workers);
            for (Future<T> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
            return results;
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS), "Cancellation workers should terminate");
        }
    }

    private record Attempt(boolean succeeded, String code) {}
}
