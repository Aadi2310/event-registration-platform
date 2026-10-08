package com.aadi.event_registration.notification.repository;

import com.aadi.event_registration.notification.entity.EmailRetry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;

public interface EmailRetryRepository extends JpaRepository<EmailRetry, Long> {
    @Query(value = "select * from email_retry_queue where status='PENDING' and next_retry_at <= :now order by id limit 50 for update skip locked", nativeQuery = true)
    List<EmailRetry> findDueForUpdate(@Param("now") Instant now);
}
