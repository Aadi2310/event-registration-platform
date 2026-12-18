package com.aadi.event_registration.registration;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

final class RegistrationConcurrencyFixture {
    private RegistrationConcurrencyFixture() {}

    static Scenario create(EventRepository events, UserRepository users, Clock clock,
                           int capacity, int waitlistCap, int attendeeCount) {
        String namespace = UUID.randomUUID().toString();
        InstantRange dates = new InstantRange(clock.instant().plus(Duration.ofHours(2)),
                clock.instant().plus(Duration.ofHours(4)));
        User organiser = users.saveAndFlush(User.builder()
                .name("Concurrency organiser")
                .email("organiser-" + namespace + "@example.test")
                .password("test-password-hash")
                .role(Role.ORGANISER)
                .isVerified(true)
                .isActive(true)
                .createdAt(clock.instant())
                .build());
        Event event = events.saveAndFlush(Event.builder()
                .title("Concurrency test " + namespace)
                .venue("Test venue")
                .eventDateTime(dates.start())
                .endDate(dates.end())
                .maxCapacity(capacity)
                .waitlistCap(waitlistCap)
                .ticketPrice(new BigDecimal("10.00"))
                .organiser(organiser)
                .status(EventStatus.PUBLISHED)
                .createdAt(clock.instant())
                .updatedAt(clock.instant())
                .build());
        List<User> attendees = users.saveAll(IntStream.range(0, attendeeCount)
                .mapToObj(index -> User.builder()
                        .name("Attendee " + index)
                        .email("attendee-" + index + "-" + namespace + "@example.test")
                        .password("test-password-hash")
                        .role(Role.ATTENDEE)
                        .isVerified(true)
                        .isActive(true)
                        .createdAt(clock.instant())
                        .build())
                .toList());
        users.flush();
        return new Scenario(event.getId(), organiser.getId(), attendees.stream().map(User::getId).toList());
    }

    record Scenario(Long eventId, Long organiserId, List<Long> attendeeIds) {}
    private record InstantRange(java.time.Instant start, java.time.Instant end) {}
}
