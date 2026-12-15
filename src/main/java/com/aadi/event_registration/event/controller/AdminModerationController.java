package com.aadi.event_registration.event.controller;

import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.service.AdminEventCommandService;
import com.aadi.event_registration.admin.service.AdminEventService;
import com.aadi.event_registration.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/admin/moderation/events")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminModerationController {
    private final AdminEventCommandService commands;
    private final AdminEventService adminEvents;

    @GetMapping
    public PageResponse<EventResponse> queue(@RequestParam(defaultValue = "false") boolean flagged,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return adminEvents.moderationQueue(flagged, page, size);
    }

    @PatchMapping("/{id}/approve")
    public EventResponse approve(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.approve(id, principal.getId());
    }

    @PatchMapping("/{id}/reject")
    public EventResponse reject(@PathVariable Long id, @Valid @RequestBody ModerationDecision request,
                                @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.reject(id, principal.getId(), request.reason());
    }

    @PatchMapping("/{id}/flag")
    public EventResponse flag(@PathVariable Long id, @Valid @RequestBody ModerationDecision request,
                              @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.flag(id, principal.getId(), request.reason());
    }

    @DeleteMapping("/{id}/flag")
    public EventResponse clearFlag(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        return commands.clearFlag(id, principal.getId());
    }

    public record ModerationDecision(@NotBlank @Size(max = 500) String reason) {}
}
