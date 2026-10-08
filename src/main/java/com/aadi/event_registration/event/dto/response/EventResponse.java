package com.aadi.event_registration.event.dto.response;

import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.entity.Event;

import java.math.BigDecimal;
import java.time.Instant;

public record EventResponse(Long id, String title, String description, String category, String coverImageUrl, String venue, Instant eventDateTime,
                            Instant endDate, Integer maxCapacity, Integer waitlistCap, BigDecimal ticketPrice,
                            OrganiserInfo organiser, EventStatus status, boolean featured, boolean suppressed,
                            Instant moderationSubmittedAt, Instant moderationReviewedAt, String moderationReason,
                            boolean flagged, String flagReason,
                            Instant createdAt, Instant updatedAt) {
    public record OrganiserInfo(Long id, String name, String email) {}

    public static EventResponse from(Event event) {
        return new EventResponse(event.getId(), event.getTitle(), event.getDescription(), event.getCategory(), event.getCoverImageUrl(), event.getVenue(),
                event.getEventDateTime(), event.getEndDate(), event.getMaxCapacity(), event.getWaitlistCap(),
                event.getTicketPrice(), new OrganiserInfo(event.getOrganiser().getId(), event.getOrganiser().getName(),
                event.getOrganiser().getEmail()), event.getStatus(), event.isFeatured(), event.isSuppressed(),
                event.getModerationSubmittedAt(), event.getModerationReviewedAt(), event.getModerationReason(),
                event.isFlagged(), event.getFlagReason(),
                event.getCreatedAt(), event.getUpdatedAt());
    }
}
