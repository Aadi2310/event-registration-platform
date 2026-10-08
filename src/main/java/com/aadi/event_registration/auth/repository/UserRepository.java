package com.aadi.event_registration.auth.repository;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.common.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    boolean existsByRole(Role role);

    @Query("select u from User u where (:query is null or lower(u.name) like lower(concat('%',:query,'%')) or lower(u.email) like lower(concat('%',:query,'%')))")
    Page<User> searchUsers(@Param("query") String query, Pageable pageable);
}
