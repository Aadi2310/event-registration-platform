package com.aadi.event_registration.event;

import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.event.service.EventCancellationChunkService;
import com.aadi.event_registration.event.service.EventRegistrationCancelled;
import com.aadi.event_registration.registration.entity.CancelReason;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.entity.RefundStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventCancellationChunkServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void confirmedBookingGetsFullRefundAndCancellationNotice() {
        EventRepository events = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        ApplicationEventPublisher domainEvents = mock(ApplicationEventPublisher.class);
        Event event = new Event();
        event.setId(5L);
        Registration registration = new Registration();
        registration.setId(9L);
        registration.setEvent(event);
        registration.setStatus(RegistrationStatus.CONFIRMED);
        registration.setAmountPaid(new BigDecimal("37.50"));
        when(events.findByIdForUpdateIncludingDeleted(5L)).thenReturn(Optional.of(event));
        when(registrations.findEventCancellationChunk(5L, 0L)).thenReturn(List.of(registration));
        when(tickets.findByRegistrationIdForUpdate(9L)).thenReturn(List.of());

        EventCancellationChunkService service = new EventCancellationChunkService(events, registrations, tickets,
                domainEvents, CLOCK);
        EventCancellationChunkService.Result result = service.process(5L, 0L);

        assertTrue(result.done());
        assertEquals(RegistrationStatus.CANCELLED, registration.getStatus());
        assertEquals(CancelReason.EVENT_CANCELLED, registration.getCancelReason());
        assertEquals(new BigDecimal("37.50"), registration.getRefundAmount());
        assertEquals(RefundStatus.PENDING, registration.getRefundStatus());
        assertEquals(CLOCK.instant(), event.getCancellationProcessedAt());
        verify(domainEvents).publishEvent(new EventRegistrationCancelled(9L));
    }
}
