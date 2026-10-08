package com.aadi.event_registration.ticketing.repository;

import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select t from Ticket t where t.registration.id = :registrationId order by t.id")
    List<Ticket> findByRegistrationIdForUpdate(@Param("registrationId") Long registrationId);

    List<Ticket> findByRegistrationId(Long registrationId);
    Optional<Ticket> findByToken(String token);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Ticket t set t.status = :used, t.usedAt = :usedAt, t.checkedInBy = :checkedInBy where t.id = :id and t.status = :confirmed")
    int claimForCheckIn(@Param("id") Long id, @Param("confirmed") TicketStatus confirmed,
                        @Param("used") TicketStatus used, @Param("usedAt") Instant usedAt,
                        @Param("checkedInBy") User checkedInBy);

    @Modifying
    @Query("update Ticket t set t.status = :cancelled where t.registration.id = :registrationId and t.status = :confirmed")
    int cancelConfirmedForRegistration(@Param("registrationId") Long registrationId,
                                       @Param("confirmed") TicketStatus confirmed,
                                       @Param("cancelled") TicketStatus cancelled);

    @Query("select count(t) from Ticket t join t.registration r where r.event.id = :eventId and r.status in :activeStatuses and lower(t.holderEmail) in :emails")
    long countActiveTicketEmails(@Param("eventId") Long eventId,
                                 @Param("activeStatuses") List<RegistrationStatus> activeStatuses,
                                 @Param("emails") List<String> emails);
}
