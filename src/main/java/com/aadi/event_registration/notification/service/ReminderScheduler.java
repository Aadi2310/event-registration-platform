package com.aadi.event_registration.notification.service;

import com.aadi.event_registration.common.util.RedisJobLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class ReminderScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);
    private final RedisJobLock lock;
    private final ReminderService reminders;

    public ReminderScheduler(RedisJobLock lock, ReminderService reminders) {
        this.lock = lock;
        this.reminders = reminders;
    }

    @Scheduled(cron = "${app.reminder.cron}")
    public void sendReminders() {
        try {
            lock.run("event-reminders", Duration.ofMinutes(5), reminders::processBatch);
        } catch (RuntimeException failure) {
            log.warn("Reminder job failed ({})", failure.getClass().getSimpleName());
        }
    }
}
