package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.config.AppProperties;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.Clock;
import java.util.Map;

@Service
public class EmailDeliveryService {
    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryService.class);
    private final JavaMailSender mailSender;
    private final TemplateEngine templates;
    private final AppProperties properties;
    private final EmailRetryService retryService;
    private final ThreadPoolTaskExecutor mailExecutor;
    private final Clock clock;

    public EmailDeliveryService(JavaMailSender mailSender, TemplateEngine templates, AppProperties properties,
                                EmailRetryService retryService, ThreadPoolTaskExecutor mailExecutor, Clock clock) {
        this.mailSender = mailSender;
        this.templates = templates;
        this.properties = properties;
        this.retryService = retryService;
        this.mailExecutor = mailExecutor;
        this.clock = clock;
    }

    public void dispatch(String recipient, String subject, String template, Map<String, Object> variables) {
        Context context = new Context();
        variables.forEach(context::setVariable);
        String html = templates.process("email/" + template, context);
        String plain = variables.getOrDefault("plainText", "Open the email in an HTML-capable client.").toString();
        try {
            mailExecutor.execute(() -> sendOrQueue(recipient, subject, plain, html));
        } catch (java.util.concurrent.RejectedExecutionException rejected) {
            retryService.enqueue(recipient, subject, html, 0, clock.instant(), "EXECUTOR_REJECTED");
        }
    }

    public void sendStored(String recipient, String subject, String html) throws Exception {
        send(recipient, subject, "Open the email in an HTML-capable client.", html);
    }

    private void sendOrQueue(String recipient, String subject, String plain, String html) {
        try {
            send(recipient, subject, plain, html);
        } catch (Exception failure) {
            log.warn("Email delivery failed; queuing retry ({})", failure.getClass().getSimpleName());
            try {
                retryService.enqueue(recipient, subject, html, failure);
            } catch (Exception queueFailure) {
                log.error("Failed to persist email retry ({})", queueFailure.getClass().getSimpleName());
            }
        }
    }

    private void send(String recipient, String subject, String plain, String html) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(properties.mail().from());
        helper.setTo(recipient);
        helper.setSubject(subject);
        helper.setText(plain, html);
        mailSender.send(message);
    }
}
