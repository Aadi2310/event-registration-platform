package com.aadi.event_registration.event.controller;

import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.service.EventService;
import com.aadi.event_registration.admin.service.AdminEventService;
import com.aadi.event_registration.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/admin/moderation/events")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminModerationController {
    private final EventService events;
    private final AdminEventService adminEvents;
    private final AuditLogService audit;

    @GetMapping
    public PageResponse<EventResponse> queue(@RequestParam(defaultValue = "false") boolean flagged,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return adminEvents.moderationQueue(flagged, page, size);
    }

    @PatchMapping("/{id}/approve")
    @Transactional
    public EventResponse approve(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        EventResponse response = events.approve(id, principal.getId());
        audit.record(principal.getId(), "EVENT_APPROVED", "EVENT", id, Map.of());
        return response;
    }

    @PatchMapping("/{id}/reject")
    @Transactional
    public EventResponse reject(@PathVariable Long id, @Valid @RequestBody ModerationDecision request,
                                @AuthenticationPrincipal CustomUserDetails principal) {
        EventResponse response = events.reject(id, principal.getId(), request.reason());
        audit.record(principal.getId(), "EVENT_REJECTED", "EVENT", id, Map.of("reason", request.reason()));
        return response;
    }

    @PatchMapping("/{id}/flag")
    @Transactional
    public EventResponse flag(@PathVariable Long id, @Valid @RequestBody ModerationDecision request,
                              @AuthenticationPrincipal CustomUserDetails principal) {
        EventResponse response = events.flag(id, principal.getId(), request.reason());
        audit.record(principal.getId(), "EVENT_FLAGGED", "EVENT", id, Map.of("reason", request.reason().trim()));
        return response;
    }

    @DeleteMapping("/{id}/flag")
    @Transactional
    public EventResponse clearFlag(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        EventResponse response = events.clearFlag(id);
        audit.record(principal.getId(), "EVENT_FLAG_CLEARED", "EVENT", id, Map.of());
        return response;
    }

    public record ModerationDecision(@NotBlank @Size(max = 500) String reason) {}
}
