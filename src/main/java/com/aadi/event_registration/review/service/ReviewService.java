package com.aadi.event_registration.review.service;

import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.review.dto.CreateReviewRequest;
import com.aadi.event_registration.review.dto.ReviewResponse;
import com.aadi.event_registration.review.entity.EventReview;
import com.aadi.event_registration.review.entity.ReviewStatus;
import com.aadi.event_registration.review.repository.EventReviewRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;

@Service
public class ReviewService {
    private final EventReviewRepository reviews;
    private final EventRepository events;
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final AuditLogService audit;
    private final Clock clock;

    public ReviewService(EventReviewRepository reviews, EventRepository events, UserRepository users,
                         JdbcTemplate jdbc, AuditLogService audit, Clock clock) {
        this.reviews = reviews; this.events = events; this.users = users;
        this.jdbc = jdbc; this.audit = audit; this.clock = clock;
    }

    @Transactional
    public ReviewResponse create(Long eventId, Long userId, CreateReviewRequest request) {
        Event event = events.findById(eventId).orElseThrow(() -> notFound("Event not found"));
        if (event.getStatus() != EventStatus.COMPLETED)
            throw new ApiException(HttpStatus.CONFLICT, "EVENT_NOT_COMPLETED", "Reviews are available after the event is completed");
        boolean checkedIn = jdbc.queryForObject("select exists(select 1 from tickets t join registrations r on r.id=t.registration_id where r.event_id=? and r.user_id=? and t.status='USED')",
                Boolean.class, eventId, userId);
        if (!Boolean.TRUE.equals(checkedIn))
            throw new ApiException(HttpStatus.FORBIDDEN, "REVIEW_NOT_ELIGIBLE", "Only checked-in attendees can review this event");
        if (reviews.existsByEvent_IdAndUser_Id(eventId, userId))
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_ALREADY_EXISTS", "You have already reviewed this event");
        User user = users.findById(userId).orElseThrow(() -> notFound("User not found"));
        EventReview review = new EventReview();
        review.setEvent(event); review.setUser(user); review.setRating(request.rating());
        review.setComment(request.comment() == null || request.comment().isBlank() ? null : request.comment().trim());
        review.setStatus(ReviewStatus.PENDING); review.setCreatedAt(clock.instant()); review.setUpdatedAt(clock.instant());
        try { review = reviews.saveAndFlush(review); }
        catch (DataIntegrityViolationException duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_ALREADY_EXISTS", "You have already reviewed this event");
        }
        audit.record(userId, "REVIEW_SUBMITTED", "EVENT_REVIEW", review.getId(), Map.of("eventId", eventId, "rating", request.rating()));
        return ReviewResponse.from(review);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> publicReviews(Long eventId, int page, int size) {
        if (!events.existsById(eventId)) throw notFound("Event not found");
        var result = reviews.findByEvent_IdAndStatus(eventId, ReviewStatus.APPROVED, page(page, size));
        return PageResponse.from(result, ReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> queue(int page, int size) {
        return PageResponse.from(reviews.findByStatus(ReviewStatus.PENDING, page(page, size)), ReviewResponse::from);
    }

    @Transactional
    public ReviewResponse moderate(Long id, Long moderatorId, boolean approve, String reason) {
        EventReview review = reviews.findByIdAndStatus(id, ReviewStatus.PENDING)
                .orElseThrow(() -> notFound("Pending review not found"));
        if (!approve && (reason == null || reason.isBlank()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "A rejection reason is required");
        User moderator = users.findById(moderatorId).orElseThrow(() -> notFound("User not found"));
        review.setStatus(approve ? ReviewStatus.APPROVED : ReviewStatus.REJECTED);
        review.setModeratedBy(moderator); review.setModeratedAt(clock.instant());
        review.setModerationReason(approve ? null : reason.trim()); review.setUpdatedAt(clock.instant());
        audit.record(moderatorId, approve ? "REVIEW_APPROVED" : "REVIEW_REJECTED", "EVENT_REVIEW", id,
                Map.of("eventId", review.getEvent().getId(), "reason", approve ? "" : reason.trim()));
        return ReviewResponse.from(reviews.save(review));
    }

    private static org.springframework.data.domain.Pageable page(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
    }
    private static ApiException notFound(String message) { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message); }
}
