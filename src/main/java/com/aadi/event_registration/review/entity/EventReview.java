package com.aadi.event_registration.review.entity;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.event.entity.Event;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "event_reviews", uniqueConstraints = @UniqueConstraint(name = "uq_event_review_user", columnNames = {"event_id", "user_id"}),
        indexes = @Index(name = "ix_review_queue", columnList = "status, created_at"))
@Getter @Setter @NoArgsConstructor
public class EventReview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "event_id", nullable = false)
    private Event event;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Column(nullable = false)
    private int rating;
    @Column(name = "comment_text", length = 2000)
    private String comment;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    private ReviewStatus status = ReviewStatus.PENDING;
    @Column(name = "moderation_reason", length = 500)
    private String moderationReason;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "moderated_by")
    private User moderatedBy;
    @Column(name = "moderated_at", columnDefinition = "DATETIME(3)")
    private Instant moderatedAt;
    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant updatedAt;
}
