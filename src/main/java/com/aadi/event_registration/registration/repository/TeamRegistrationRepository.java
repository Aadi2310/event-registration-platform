package com.aadi.event_registration.registration.repository;

import com.aadi.event_registration.registration.entity.TeamRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TeamRegistrationRepository extends JpaRepository<TeamRegistration, Long> {
    @Query("select t from TeamRegistration t join fetch t.leadUser where t.registration.id = :registrationId")
    Optional<TeamRegistration> findByRegistrationId(@Param("registrationId") Long registrationId);
}
