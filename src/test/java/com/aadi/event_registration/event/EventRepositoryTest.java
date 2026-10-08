package com.aadi.event_registration.event;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.IntegrationTestBase;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
public class EventRepositoryTest extends IntegrationTestBase {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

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
}
