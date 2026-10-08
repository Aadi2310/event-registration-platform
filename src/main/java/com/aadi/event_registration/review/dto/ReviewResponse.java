package com.aadi.event_registration.review.dto;

import com.aadi.event_registration.review.entity.EventReview;
import com.aadi.event_registration.review.entity.ReviewStatus;
import java.time.Instant;

public record ReviewResponse(Long id, Long eventId, Long userId, String attendeeName, int rating,
                             String comment, ReviewStatus status, String moderationReason, Instant createdAt) {
    public static ReviewResponse from(EventReview review) {
        return new ReviewResponse(review.getId(), review.getEvent().getId(), review.getUser().getId(),
                review.getUser().getName(), review.getRating(), review.getComment(), review.getStatus(),
                review.getModerationReason(), review.getCreatedAt());
    }
}
