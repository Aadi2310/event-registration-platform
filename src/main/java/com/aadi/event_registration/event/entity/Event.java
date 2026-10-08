package com.aadi.event_registration.event.entity;

//import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.common.enums.EventStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "events")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 60)
    @Builder.Default
    private String category = "Other";

    @Column(name = "cover_image_url", length = 2000)
    private String coverImageUrl;

    @Column(nullable = false, length = 300)
    private String venue;

    @Column(name = "event_date", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant eventDateTime;

    @Column(name = "end_date", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant endDate;

    @Column(nullable = false)
    private Integer maxCapacity;

    @Column(name = "waitlist_cap", nullable = false)
    @Builder.Default
    private Integer waitlistCap = 50;

    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private BigDecimal ticketPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organiser_id", nullable = false)
    private User organiser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private EventStatus status = EventStatus.DRAFT;

    @Column(name = "is_featured", nullable = false)
    @Builder.Default
    private boolean featured = false;

    @Column(name = "is_suppressed", nullable = false)
    @Builder.Default
    private boolean suppressed = false;

    @Column(name = "refund_eligible", nullable = false)
    @Builder.Default
    private boolean refundEligible = false;

    @Column(name = "moderation_submitted_at", columnDefinition = "DATETIME(3)")
    private Instant moderationSubmittedAt;

    @Column(name = "moderation_reviewed_at", columnDefinition = "DATETIME(3)")
    private Instant moderationReviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moderation_reviewer_id")
    private User moderationReviewer;

    @Column(name = "moderation_reason", length = 500)
    private String moderationReason;

    @Column(name = "is_flagged", nullable = false)
    @Builder.Default
    private boolean flagged = false;

    @Column(name = "flag_reason", length = 500)
    private String flagReason;

    @Column(name = "flagged_at", columnDefinition = "DATETIME(3)")
    private Instant flaggedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flagged_by")
    private User flaggedBy;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancellation_processed_at", columnDefinition = "DATETIME(3)")
    private Instant cancellationProcessedAt;

    @Column(name = "deleted_at", columnDefinition = "DATETIME(3)")
    private Instant deletedAt;

    @Column(nullable = false, updatable = false, columnDefinition = "DATETIME(3)")
    private Instant createdAt;

    @Column(nullable = false, columnDefinition = "DATETIME(3)")
    private Instant updatedAt;

    @PrePersist
    void applyDefaults() {
        if (status == null) {
            status = EventStatus.DRAFT;
        }
        if (waitlistCap == null) waitlistCap = 50;
    }
}
