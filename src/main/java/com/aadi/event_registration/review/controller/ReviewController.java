package com.aadi.event_registration.review.controller;

import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.review.dto.CreateReviewRequest;
import com.aadi.event_registration.review.dto.ReviewResponse;
import com.aadi.event_registration.review.service.ReviewService;
import com.aadi.event_registration.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService service;

    @PostMapping("/api/events/{eventId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(@PathVariable Long eventId, @Valid @RequestBody CreateReviewRequest request,
                                 @AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required");
        if (principal.getRole() != com.aadi.event_registration.common.enums.Role.ATTENDEE)
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only attendees can submit reviews");
        return service.create(eventId, principal.getId(), request);
    }

    @GetMapping("/api/events/{eventId}/reviews")
    public PageResponse<ReviewResponse> publicReviews(@PathVariable Long eventId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return service.publicReviews(eventId, page, size);
    }

    @GetMapping("/api/admin/moderation/reviews")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<ReviewResponse> queue(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) { return service.queue(page, size); }

    @PatchMapping("/api/admin/moderation/reviews/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ReviewResponse moderate(@PathVariable Long id, @RequestBody ModerationBody body,
                                   @AuthenticationPrincipal CustomUserDetails principal) {
        return service.moderate(id, principal.getId(), body.approve(), body.reason());
    }

    public record ModerationBody(boolean approve, String reason) {}
}
