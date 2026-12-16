package com.aadi.event_registration.event;

import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.event.service.EventCancellationChunkService;
import com.aadi.event_registration.event.service.EventCancellationRequested;
import com.aadi.event_registration.event.service.EventCancellationService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventCancellationServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void cancellationMarksEventAndPublishesAsyncWork() {
        EventRepository events = mock(EventRepository.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        Event event = event(EventStatus.PUBLISHED);
        when(events.findByIdForUpdate(5L)).thenReturn(Optional.of(event));
        when(events.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        EventCancellationService service = service(events, publisher, mock(EventCancellationChunkService.class));

        var result = service.start(5L, 7L, Role.ORGANISER, "  weather  ");

        assertEquals("CANCELLED", result.status());
        assertTrue(event.isRefundEligible());
        assertEquals("weather", event.getCancellationReason());
        assertNull(event.getCancellationProcessedAt());
        assertEquals(CLOCK.instant(), event.getUpdatedAt());
        verify(publisher).publishEvent(new EventCancellationRequested(5L));
    }

    @Test
    void cancellationRejectsUnknownNonOwnerAndInvalidState() {
        EventRepository events = mock(EventRepository.class);
        Event event = event(EventStatus.PUBLISHED);
        when(events.findByIdForUpdate(5L)).thenReturn(Optional.of(event), Optional.of(event), Optional.empty());
        EventCancellationService service = service(events, mock(ApplicationEventPublisher.class),
                mock(EventCancellationChunkService.class));

        assertEquals("NOT_EVENT_OWNER", assertThrows(ApiException.class,
                () -> service.start(5L, 99L, Role.ORGANISER, "reason")).getCode());
        event.setStatus(EventStatus.DRAFT);
        assertEquals("INVALID_STATE_TRANSITION", assertThrows(ApiException.class,
                () -> service.start(5L, 7L, Role.ADMIN, "reason")).getCode());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.start(5L, 7L, Role.ADMIN, "reason")).getCode());
    }

    @Test
    void processingAdvancesThroughChunksUntilComplete() {
        EventCancellationChunkService chunks = mock(EventCancellationChunkService.class);
        when(chunks.process(5L, 0L)).thenReturn(new EventCancellationChunkService.Result(false, 499L));
        when(chunks.process(5L, 499L)).thenReturn(new EventCancellationChunkService.Result(true, 700L));
        EventCancellationService service = service(mock(EventRepository.class), mock(ApplicationEventPublisher.class), chunks);

        service.process(5L);

        verify(chunks).process(5L, 0L);
        verify(chunks).process(5L, 499L);
        verifyNoMoreInteractions(chunks);
    }

    private static Event event(EventStatus status) {
        Event event = new Event(); event.setId(5L); event.setStatus(status); event.setOrganiser(
                com.aadi.event_registration.auth.entity.User.builder().id(7L).build());
        return event;
    }

    private static EventCancellationService service(EventRepository events, ApplicationEventPublisher publisher,
            EventCancellationChunkService chunks) {
        return new EventCancellationService(events, publisher, chunks, CLOCK);
    }
}
