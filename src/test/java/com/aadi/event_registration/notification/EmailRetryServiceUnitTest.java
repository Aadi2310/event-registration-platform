package com.aadi.event_registration.notification;

import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.notification.entity.EmailRetry;
import com.aadi.event_registration.notification.entity.EmailRetryStatus;
import com.aadi.event_registration.notification.repository.EmailRetryRepository;
import com.aadi.event_registration.notification.service.EmailDeliveryService;
import com.aadi.event_registration.notification.service.EmailRetryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class EmailRetryServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void failedSendAdvancesBackoffAndEventuallyMarksFailed() throws Exception {
        EmailRetryRepository repository = mock(EmailRetryRepository.class);
        @SuppressWarnings("unchecked") ObjectProvider<EmailDeliveryService> provider = mock(ObjectProvider.class);
        EmailDeliveryService delivery = mock(EmailDeliveryService.class);
        when(provider.getObject()).thenReturn(delivery);
        doThrow(new java.io.IOException("smtp unavailable")).when(delivery).sendStored(anyString(), anyString(), anyString());
        EmailRetry retry = retry(1);
        when(repository.findDueForUpdate(CLOCK.instant())).thenReturn(List.of(retry));
        EmailRetryService service = new EmailRetryService(repository, properties(), CLOCK, provider);

        service.processDue();

        assertEquals(2, retry.getAttempts());
        assertEquals(EmailRetryStatus.PENDING, retry.getStatus());
        assertEquals(CLOCK.instant().plus(Duration.ofMinutes(5)), retry.getNextRetryAt());
    }

    @Test
    void reachingConfiguredAttemptLimitMarksRetryFailed() throws Exception {
        EmailRetryRepository repository = mock(EmailRetryRepository.class);
        @SuppressWarnings("unchecked") ObjectProvider<EmailDeliveryService> provider = mock(ObjectProvider.class);
        EmailDeliveryService delivery = mock(EmailDeliveryService.class);
        when(provider.getObject()).thenReturn(delivery);
        doThrow(new java.io.IOException("smtp unavailable")).when(delivery).sendStored(anyString(), anyString(), anyString());
        EmailRetry retry = retry(4);
        when(repository.findDueForUpdate(CLOCK.instant())).thenReturn(List.of(retry));
        EmailRetryService service = new EmailRetryService(repository, properties(), CLOCK, provider);

        service.processDue();

        assertEquals(5, retry.getAttempts());
        assertEquals(EmailRetryStatus.FAILED, retry.getStatus());
    }

    @Test
    void successfulDeliveryMarksRetrySentAndEmptyQueueReturnsZero() throws Exception {
        EmailRetryRepository repository = mock(EmailRetryRepository.class);
        @SuppressWarnings("unchecked") ObjectProvider<EmailDeliveryService> provider = mock(ObjectProvider.class);
        EmailDeliveryService delivery = mock(EmailDeliveryService.class);
        when(provider.getObject()).thenReturn(delivery);
        EmailRetry retry = retry(1);
        retry.setLastError("temporary");
        when(repository.findDueForUpdate(CLOCK.instant())).thenReturn(List.of(retry), List.of());
        EmailRetryService service = new EmailRetryService(repository, properties(), CLOCK, provider);

        assertEquals(1, service.processDue());
        assertEquals(EmailRetryStatus.SENT, retry.getStatus());
        assertNull(retry.getLastError());
        assertEquals(0, service.processDue());
        verify(delivery).sendStored("person@example.test", "Subject", "<p>body</p>");
    }

    @Test
    void enqueueSetsConfiguredBackoffAndErrorText() {
        EmailRetryRepository repository = mock(EmailRetryRepository.class);
        @SuppressWarnings("unchecked") ObjectProvider<EmailDeliveryService> provider = mock(ObjectProvider.class);
        EmailRetryService service = new EmailRetryService(repository, properties(), CLOCK, provider);

        service.enqueue("person@example.test", "Subject", "body", new java.io.IOException("smtp"));

        var captor = org.mockito.ArgumentCaptor.forClass(EmailRetry.class);
        verify(repository).save(captor.capture());
        assertEquals(1, captor.getValue().getAttempts());
        assertEquals(EmailRetryStatus.PENDING, captor.getValue().getStatus());
        assertEquals(CLOCK.instant().plus(Duration.ofMinutes(1)), captor.getValue().getNextRetryAt());
        assertEquals("IOException", captor.getValue().getLastError());
    }

    private static EmailRetry retry(int attempts) {
        EmailRetry retry = new EmailRetry();
        retry.setId(4L);
        retry.setRecipient("person@example.test");
        retry.setSubject("Subject");
        retry.setBody("<p>body</p>");
        retry.setAttempts(attempts);
        retry.setNextRetryAt(CLOCK.instant());
        retry.setStatus(EmailRetryStatus.PENDING);
        return retry;
    }

    private static AppProperties properties() {
        return new AppProperties("http://localhost",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5, 15, 60, 240))),
                new AppProperties.Admin("", ""), List.of());
    }
}
