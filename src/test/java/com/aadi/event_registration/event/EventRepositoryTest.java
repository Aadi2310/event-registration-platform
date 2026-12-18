package com.aadi.event_registration.event;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.admin.service.AnalyticsService;
import com.aadi.event_registration.registration.entity.CancelReason;
import com.aadi.event_registration.registration.entity.RefundStatus;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
public class EventRepositoryTest extends IntegrationTestBase {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private AnalyticsService analytics;

    @Autowired
    private Clock clock;

    @Test
    void shouldSaveAndRetrieveEvent() {
        // Given a user (organiser)
        User organiser = User.builder()
                .name("Organiser Bob")
                .email("bob@example.com")
                .password("securePassword")
                .role(Role.ORGANISER)
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build();
        User savedOrganiser = userRepository.save(organiser);

        // When saving an event
        Instant eventTime = Instant.parse("2027-09-20T10:00:00Z");
        Event event = Event.builder()
                .title("Tech Conference 2026")
                .description("All about Agentic Coding and AI.")
                .venue("Virtual Hub")
                .eventDateTime(eventTime)
                .endDate(eventTime.plusSeconds(3600))
                .maxCapacity(500)
                .ticketPrice(new BigDecimal("99.99"))
                .organiser(savedOrganiser)
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build();

        Event savedEvent = eventRepository.save(event);

        // Then retrieve it and verify details
        Optional<Event> retrievedOpt = eventRepository.findById(savedEvent.getId());
        assertThat(retrievedOpt).isPresent();
        Event retrievedEvent = retrievedOpt.get();

        assertThat(retrievedEvent.getTitle()).isEqualTo("Tech Conference 2026");
        assertThat(retrievedEvent.getDescription()).isEqualTo("All about Agentic Coding and AI.");
        assertThat(retrievedEvent.getVenue()).isEqualTo("Virtual Hub");
        assertThat(retrievedEvent.getEventDateTime()).isEqualTo(eventTime);
        assertThat(retrievedEvent.getMaxCapacity()).isEqualTo(500);
        assertThat(retrievedEvent.getTicketPrice()).isEqualByComparingTo("99.99");
        assertThat(retrievedEvent.getOrganiser().getId()).isEqualTo(savedOrganiser.getId());
        assertThat(retrievedEvent.getStatus()).isEqualTo(EventStatus.DRAFT);
        assertThat(retrievedEvent.getCreatedAt()).isNotNull();
        assertThat(retrievedEvent.getUpdatedAt()).isNotNull();
    }

    @Test
    void reminderQuerySkipsBookingsMadeInsideTheTwentyFourHourWindow() {
        User organiser = saveUser("reminder-organiser", Role.ORGANISER);
        Event event = saveEvent(organiser, EventStatus.PUBLISHED, null);
        Instant startsAt = clock.instant().plus(Duration.ofHours(20));
        event.setEventDateTime(startsAt);
        event.setEndDate(startsAt.plus(Duration.ofHours(2)));
        eventRepository.saveAndFlush(event);

        Registration bookedEarly = saveRegistration(event, saveUser("reminder-early", Role.ATTENDEE),
                startsAt.minus(Duration.ofHours(24)));
        saveRegistration(event, saveUser("reminder-late", Role.ATTENDEE), clock.instant().minus(Duration.ofMinutes(30)));

        List<Registration> due = registrationRepository.findReminderBatch(clock.instant(),
                clock.instant().plus(Duration.ofHours(24)));

        assertThat(due).extracting(Registration::getId).containsExactly(bookedEarly.getId());
    }

    @Test
    void analyticsIncludeSoftDeletedEventsAndTheirRegistrationLedger() {
        User organiser = saveUser("deleted-organiser", Role.ORGANISER);
        Event event = saveEvent(organiser, EventStatus.COMPLETED, clock.instant());
        Registration confirmed = saveRegistration(event, saveUser("deleted-confirmed", Role.ATTENDEE),
                clock.instant().minus(Duration.ofDays(2)));
        confirmed.setSeatCount(2);
        confirmed.setAmountPaid(new BigDecimal("20.00"));
        registrationRepository.saveAndFlush(confirmed);
        Registration cancelled = saveRegistration(event, saveUser("deleted-cancelled", Role.ATTENDEE),
                clock.instant().minus(Duration.ofDays(2)));
        cancelled.setStatus(RegistrationStatus.CANCELLED);
        cancelled.setAmountPaid(new BigDecimal("40.00"));
        cancelled.setRefundAmount(new BigDecimal("20.00"));
        cancelled.setRefundStatus(RefundStatus.PENDING);
        cancelled.setCancelReason(CancelReason.ATTENDEE_CANCELLED);
        registrationRepository.saveAndFlush(cancelled);

        var stats = analytics.eventStats(event.getId());
        var revenue = analytics.revenue(organiser.getId());

        assertThat(stats.confirmedRegistrations()).isEqualTo(1);
        assertThat(stats.confirmedSeats()).isEqualTo(2);
        assertThat(revenue.grossRevenue()).isEqualByComparingTo("20.00");
        assertThat(revenue.retainedCancellationFees()).isEqualByComparingTo("20.00");
        assertThat(revenue.perEvent()).extracting(item -> item.eventId()).contains(event.getId());
    }

    private User saveUser(String prefix, Role role) {
        return userRepository.saveAndFlush(User.builder().name(prefix).email(prefix + "-" + java.util.UUID.randomUUID()
                + "@example.test").password("test-password-hash").role(role).isVerified(true).isActive(true)
                .createdAt(clock.instant()).build());
    }

    private Event saveEvent(User organiser, EventStatus status, Instant deletedAt) {
        Instant start = clock.instant().plus(Duration.ofDays(10));
        return eventRepository.saveAndFlush(Event.builder().title("Analytics " + java.util.UUID.randomUUID())
                .venue("Hall").eventDateTime(start).endDate(start.plus(Duration.ofHours(2))).maxCapacity(10)
                .ticketPrice(new BigDecimal("10.00")).organiser(organiser).status(status).deletedAt(deletedAt)
                .createdAt(clock.instant()).updatedAt(clock.instant()).build());
    }

    private Registration saveRegistration(Event event, User attendee, Instant confirmedAt) {
        Registration registration = new Registration();
        registration.setEvent(event);
        registration.setUser(attendee);
        registration.setStatus(RegistrationStatus.CONFIRMED);
        registration.setRegisteredAt(confirmedAt);
        registration.setConfirmedAt(confirmedAt);
        registration.setAmountPaid(new BigDecimal("10.00"));
        return registrationRepository.saveAndFlush(registration);
    }
}
