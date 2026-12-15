package com.aadi.event_registration.event.controller;

import com.aadi.event_registration.event.dto.request.FeaturedRequest;
import com.aadi.event_registration.event.dto.request.SuppressedRequest;
import com.aadi.event_registration.event.dto.request.CancelEventRequest;
import com.aadi.event_registration.event.dto.response.EventCancellationResponse;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.service.AdminEventCommandService;
import com.aadi.event_registration.security.CustomUserDetails;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.admin.service.AnalyticsService;
import com.aadi.event_registration.admin.service.AdminEventService;
import com.aadi.event_registration.admin.dto.EventStatsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/admin/events")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminEventController {
    private final AdminEventCommandService commands;
    private final AdminEventService adminEventService;
    private final AnalyticsService analytics;

    @PatchMapping("/{id}/feature")
    public EventResponse feature(@PathVariable Long id, @Valid @RequestBody FeaturedRequest request,
                                 @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.feature(id, request.featured(), principal.getId());
    }

    @PatchMapping("/{id}/suppress")
    public EventResponse suppress(@PathVariable Long id, @Valid @RequestBody SuppressedRequest request,
                                  @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.suppress(id, request.suppressed(), principal.getId());
    }

    @org.springframework.web.bind.annotation.PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EventCancellationResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelEventRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.cancel(id, principal.getId(), principal.getRole(), request.reason());
    }

    @GetMapping
    public PageResponse<EventResponse> list(@RequestParam(defaultValue = "false") boolean includeDeleted,
            @RequestParam(required = false) EventStatus status, @RequestParam(required = false) Long organiserId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return adminEventService.list(includeDeleted, status, organiserId, page, size);
    }

    @GetMapping("/{id}/stats")
    public EventStatsResponse stats(@PathVariable Long id) {
        return analytics.eventStats(id);
    }

}
