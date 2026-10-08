package com.aadi.event_registration.review.repository;

import com.aadi.event_registration.review.entity.EventReview;
import com.aadi.event_registration.review.entity.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EventReviewRepository extends JpaRepository<EventReview, Long> {
    Page<EventReview> findByEvent_IdAndStatus(Long eventId, ReviewStatus status, Pageable pageable);
    Page<EventReview> findByStatus(ReviewStatus status, Pageable pageable);
    Optional<EventReview> findByIdAndStatus(Long id, ReviewStatus status);
    boolean existsByEvent_IdAndUser_Id(Long eventId, Long userId);

    @Query("select avg(r.rating) from EventReview r where r.event.id=:eventId and r.status=:status")
    Double averageApprovedRating(@Param("eventId") Long eventId, @Param("status") ReviewStatus status);

    long countByEvent_IdAndStatus(Long eventId, ReviewStatus status);
}
