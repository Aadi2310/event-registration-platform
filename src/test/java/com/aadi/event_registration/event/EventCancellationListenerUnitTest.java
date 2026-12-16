package com.aadi.event_registration.event;

import com.aadi.event_registration.event.service.EventCancellationListener;
import com.aadi.event_registration.event.service.EventCancellationRequested;
import com.aadi.event_registration.event.service.EventCancellationService;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskExecutor;

import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

class EventCancellationListenerUnitTest {
    @Test
    void dispatchesCancellationAndDefersWhenExecutorRejects() {
        EventCancellationService service = mock(EventCancellationService.class);
        TaskExecutor direct = Runnable::run;
        new EventCancellationListener(direct, service).afterCommit(new EventCancellationRequested(5L));
        verify(service).process(5L);

        TaskExecutor rejecting = task -> { throw new RejectedExecutionException("full"); };
        assertDoesNotThrow(() -> new EventCancellationListener(rejecting, service)
                .afterCommit(new EventCancellationRequested(6L)));
        verifyNoMoreInteractions(service);
    }
}
