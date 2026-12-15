package com.aadi.event_registration.notification;

import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.notification.service.EmailDeliveryService;
import com.aadi.event_registration.notification.service.EmailRetryService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.thymeleaf.TemplateEngine;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EmailDeliveryServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void smtpFailureQueuesTheMessageWithoutThrowingToTheCaller() {
        JavaMailSender sender = mock(JavaMailSender.class);
        TemplateEngine templates = mock(TemplateEngine.class);
        EmailRetryService retries = mock(EmailRetryService.class);
        ThreadPoolTaskExecutor executor = mock(ThreadPoolTaskExecutor.class);
        when(templates.process(eq("email/registration-confirmed.html"), any())).thenReturn("<p>ticket</p>");
        when(sender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        doThrow(new MailSendException("SMTP is unavailable")).when(sender).send(any(MimeMessage.class));
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(executor).execute(any(Runnable.class));

        service(sender, templates, retries, executor).dispatch("attendee@example.test", "Ticket", 
                "registration-confirmed.html", Map.of("plainText", "Your ticket"));

        verify(retries).enqueue(eq("attendee@example.test"), eq("Ticket"), eq("<p>ticket</p>"),
                any(MailSendException.class));
    }

    @Test
    void saturatedMailExecutorPersistsMessageForLaterRetry() {
        JavaMailSender sender = mock(JavaMailSender.class);
        TemplateEngine templates = mock(TemplateEngine.class);
        EmailRetryService retries = mock(EmailRetryService.class);
        ThreadPoolTaskExecutor executor = mock(ThreadPoolTaskExecutor.class);
        when(templates.process(eq("email/registration-confirmed.html"), any())).thenReturn("<p>ticket</p>");
        doThrow(new RejectedExecutionException("mail queue full")).when(executor).execute(any(Runnable.class));

        service(sender, templates, retries, executor).dispatch("attendee@example.test", "Ticket",
                "registration-confirmed.html", Map.of("plainText", "Your ticket"));

        verify(retries).enqueue("attendee@example.test", "Ticket", "<p>ticket</p>", 0, CLOCK.instant(),
                "EXECUTOR_REJECTED");
        verifyNoInteractions(sender);
    }

    private static EmailDeliveryService service(JavaMailSender sender, TemplateEngine templates,
            EmailRetryService retries, ThreadPoolTaskExecutor executor) {
        AppProperties properties = new AppProperties("http://localhost",
                new AppProperties.Jwt("01234567890123456789012345678901", Duration.ofMinutes(15), Duration.ofDays(7)),
                new AppProperties.Tokens(Duration.ofMinutes(15), Duration.ofMinutes(15)),
                new AppProperties.Login(5, Duration.ofMinutes(15)), new AppProperties.Refund("168h:100,48h:50,0h:0"),
                new AppProperties.Waitlist(50, 1000), new AppProperties.Team(2, 10),
                new AppProperties.Checkin(Duration.ofHours(2)),
                new AppProperties.Mail("no-reply@example.test", new AppProperties.Mail.Retry(5, List.of(1, 5))),
                new AppProperties.Admin("", ""), List.of());
        return new EmailDeliveryService(sender, templates, properties, retries, executor, CLOCK);
    }
}
