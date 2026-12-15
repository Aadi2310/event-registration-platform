package com.aadi.event_registration.event.repository;

import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.entity.Event;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    @Query("""
            select e from Event e where e.status = :published and e.suppressed = false and e.flagged = false and e.eventDateTime > :now
              and (:query is null or lower(e.title) like lower(concat('%', :query, '%')))
              and (:startAt is null or e.eventDateTime >= :startAt)
              and (:endAt is null or e.eventDateTime <= :endAt)
              and (:featured is null or e.featured = :featured)
              and (:category is null or lower(e.category) = lower(:category))
            """)
    Page<Event> findPublicEvents(@Param("published") EventStatus published, @Param("now") Instant now,
                                 @Param("query") String query, @Param("startAt") Instant startAt,
                                 @Param("endAt") Instant endAt, @Param("featured") Boolean featured,
                                 @Param("category") String category,
                                 Pageable pageable);

    Page<Event> findByOrganiser_Id(Long organiserId, Pageable pageable);
    Page<Event> findByOrganiser_IdAndStatus(Long organiserId, EventStatus status, Pageable pageable);
    Page<Event> findByStatusAndFlaggedFalse(EventStatus status, Pageable pageable);
    Page<Event> findByFlaggedTrue(Pageable pageable);
    @Query("select e.id from Event e where e.status = :status and e.eventDateTime <= :now order by e.id")
    List<Long> findDueStartIds(@Param("status") EventStatus status, @Param("now") Instant now);

    @Query("select e.id from Event e where e.status = :status and e.endDate <= :now order by e.id")
    List<Long> findDueCompletionIds(@Param("status") EventStatus status, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);

    @Query(value = "select count(*) from registrations where event_id = :eventId and status in ('CONFIRMED','WAITLISTED')",
            nativeQuery = true)
    long countActiveRegistrations(@Param("eventId") Long eventId);

    @Query(value = "select coalesce(sum(seat_count), 0) from registrations where event_id = :eventId and status = 'CONFIRMED'",
            nativeQuery = true)
    long countConfirmedSeats(@Param("eventId") Long eventId);

    @Query(value = "select count(*) from registrations where event_id=:eventId and status='WAITLISTED'", nativeQuery = true)
    long countWaitlisted(@Param("eventId") Long eventId);

    @Modifying
    @Query(value = "update registrations set status='CANCELLED', cancel_reason='WAITLIST_EXPIRED', cancelled_at=:now where event_id=:eventId and status='WAITLISTED'",
            nativeQuery = true)
    int expireWaitlistAtStart(@Param("eventId") Long eventId, @Param("now") Instant now);

    @Query(value = "select * from events where id=:id for update", nativeQuery = true)
    Optional<Event> findByIdForUpdateIncludingDeleted(@Param("id") Long id);

    @Query(value = "select id from events where status='CANCELLED' and cancellation_processed_at is null and updated_at < :cutoff order by id limit 100", nativeQuery = true)
    List<Long> findUnprocessedCancellationIds(@Param("cutoff") Instant cutoff);

    @Query(value = "select * from events e where (:includeDeleted = true or e.deleted_at is null) and (:status is null or e.status = :status) and (:organiserId is null or e.organiser_id = :organiserId)",
            countQuery = "select count(*) from events e where (:includeDeleted = true or e.deleted_at is null) and (:status is null or e.status = :status) and (:organiserId is null or e.organiser_id = :organiserId)",
            nativeQuery = true)
    Page<Event> findAdminEvents(@Param("includeDeleted") boolean includeDeleted, @Param("status") String status,
                                @Param("organiserId") Long organiserId, Pageable pageable);

    @Query(value = "select * from events where id=:id", nativeQuery = true)
    Optional<Event> findByIdIncludingDeleted(@Param("id") Long id);
}
