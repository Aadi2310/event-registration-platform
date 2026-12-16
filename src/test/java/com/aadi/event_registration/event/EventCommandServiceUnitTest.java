package com.aadi.event_registration.event;

import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.event.service.AdminEventCommandService;
import com.aadi.event_registration.event.service.EventCancellationService;
import com.aadi.event_registration.event.service.EventCommandService;
import com.aadi.event_registration.event.service.EventService;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventCommandServiceUnitTest {
    @Test
    void organiserCommandsRunDomainActionAndWriteAuditEntry() {
        EventService events = mock(EventService.class);
        EventCancellationService cancellations = mock(EventCancellationService.class);
        AuditLogService audit = mock(AuditLogService.class);
        EventCommandService commands = new EventCommandService(events, cancellations, audit);

        commands.submitForReview(5L, 7L);
        commands.cancel(5L, 7L, Role.ORGANISER, "weather");

        verify(events).publish(5L, 7L);
        verify(cancellations).start(5L, 7L, Role.ORGANISER, "weather");
        verify(audit).record(7L, "EVENT_SUBMITTED_FOR_REVIEW", "EVENT", 5L, java.util.Map.of());
        verify(audit).record(7L, "EVENT_CANCELLATION_STARTED", "EVENT", 5L, java.util.Map.of("reason", "weather"));
    }

    @Test
    void adminCommandsAuditEachModerationAction() {
        EventService events = mock(EventService.class);
        EventCancellationService cancellations = mock(EventCancellationService.class);
        AuditLogService audit = mock(AuditLogService.class);
        AdminEventCommandService commands = new AdminEventCommandService(events, cancellations, audit);

        commands.feature(5L, true, 2L);
        commands.feature(5L, false, 2L);
        commands.suppress(5L, true, 2L);
        commands.suppress(5L, false, 2L);
        commands.cancel(5L, 2L, Role.ADMIN, "incident");
        commands.approve(5L, 2L);
        commands.reject(5L, 2L, "incomplete");
        commands.flag(5L, 2L, "  concern ");
        commands.clearFlag(5L, 2L);

        verify(events).setFeatured(5L, true);
        verify(events).setFeatured(5L, false);
        verify(events).setSuppressed(5L, true);
        verify(events).setSuppressed(5L, false);
        verify(cancellations).start(5L, 2L, Role.ADMIN, "incident");
        verify(events).approve(5L, 2L);
        verify(events).reject(5L, 2L, "incomplete");
        verify(events).flag(5L, 2L, "  concern ");
        verify(events).clearFlag(5L);
        verify(audit).record(2L, "EVENT_FEATURED", "EVENT", 5L, java.util.Map.of());
        verify(audit).record(2L, "EVENT_UNFEATURED", "EVENT", 5L, java.util.Map.of());
        verify(audit).record(2L, "EVENT_SUPPRESSED", "EVENT", 5L, java.util.Map.of());
        verify(audit).record(2L, "EVENT_UNSUPPRESSED", "EVENT", 5L, java.util.Map.of());
        verify(audit).record(2L, "EVENT_CANCELLATION_STARTED", "EVENT", 5L, java.util.Map.of("reason", "incident"));
        verify(audit).record(2L, "EVENT_APPROVED", "EVENT", 5L, java.util.Map.of());
        verify(audit).record(2L, "EVENT_REJECTED", "EVENT", 5L, java.util.Map.of("reason", "incomplete"));
        verify(audit).record(2L, "EVENT_FLAGGED", "EVENT", 5L, java.util.Map.of("reason", "concern"));
        verify(audit).record(2L, "EVENT_FLAG_CLEARED", "EVENT", 5L, java.util.Map.of());
    }
}
