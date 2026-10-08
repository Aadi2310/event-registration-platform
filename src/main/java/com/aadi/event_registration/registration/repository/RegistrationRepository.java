package com.aadi.event_registration.registration.repository;

import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select r from Registration r where r.id = :id")
    Optional<Registration> findByIdForUpdate(@Param("id") Long id);

    boolean existsByUserIdAndEventIdAndStatusIn(Long userId, Long eventId, Collection<RegistrationStatus> statuses);
    long countByEventIdAndStatus(Long eventId, RegistrationStatus status);

    @Query("select coalesce(sum(r.seatCount), 0) from Registration r where r.event.id = :eventId and r.status = :status")
    long sumSeatsByEventAndStatus(@Param("eventId") Long eventId, @Param("status") RegistrationStatus status);

    @Query("select r from Registration r where r.event.id = :eventId and r.status = :status and r.seatCount <= :free order by r.registeredAt, r.id")
    List<Registration> findPromotable(@Param("eventId") Long eventId, @Param("status") RegistrationStatus status,
                                      @Param("free") int free, Pageable pageable);

    @Query("select count(r) from Registration r where r.event.id = :eventId and r.status = :status and (r.registeredAt < :registeredAt or (r.registeredAt = :registeredAt and r.id < :id))")
    long countAhead(@Param("eventId") Long eventId, @Param("status") RegistrationStatus status,
                    @Param("registeredAt") java.time.Instant registeredAt, @Param("id") Long id);

    Page<Registration> findByUserIdOrderByRegisteredAtDesc(Long userId, Pageable pageable);
    Page<Registration> findByEventIdAndStatus(Long eventId, RegistrationStatus status, Pageable pageable);
    Page<Registration> findByEventId(Long eventId, Pageable pageable);

    @Query(value = "select r.* from registrations r join events e on e.id=r.event_id where r.status='CONFIRMED' and e.status='PUBLISHED' and e.event_date > :now and e.event_date <= :upperBound and r.reminder_sent_at is null and r.confirmed_at <= date_sub(e.event_date, interval 24 hour) order by r.id limit 100 for update skip locked", nativeQuery = true)
    List<Registration> findReminderBatch(@Param("now") Instant now, @Param("upperBound") Instant upperBound);

    @Query(value = "select * from registrations where event_id=:eventId and id>:lastId and status in ('CONFIRMED','WAITLISTED') order by id limit 500 for update skip locked", nativeQuery = true)
    List<Registration> findEventCancellationChunk(@Param("eventId") Long eventId, @Param("lastId") Long lastId);
}
