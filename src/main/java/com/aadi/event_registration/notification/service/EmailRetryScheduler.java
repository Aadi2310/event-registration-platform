package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.common.util.RedisJobLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class EmailRetryScheduler {
    private static final Logger log = LoggerFactory.getLogger(EmailRetryScheduler.class);
    private final RedisJobLock lock;
    private final EmailRetryService retries;

    public EmailRetryScheduler(RedisJobLock lock, EmailRetryService retries) {
        this.lock = lock;
        this.retries = retries;
    }

    @Scheduled(fixedDelay = 60_000)
    public void retryDueEmails() {
        try {
            lock.run("email-retry", Duration.ofMinutes(5), retries::processDue);
        } catch (RuntimeException failure) {
            log.warn("Email retry job failed ({})", failure.getClass().getSimpleName());
        }
    }
}
