package com.aadi.event_registration.event.controller;

import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.dto.request.CancelEventRequest;
import com.aadi.event_registration.event.dto.request.CreateEventRequest;
import com.aadi.event_registration.event.dto.request.UpdateEventRequest;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.dto.response.EventCancellationResponse;
import com.aadi.event_registration.event.dto.response.EventAvailabilityResponse;
import com.aadi.event_registration.event.service.EventCancellationService;
import com.aadi.event_registration.event.service.EventService;
import com.aadi.event_registration.security.CustomUserDetails;
import com.aadi.event_registration.audit.service.AuditLogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {
    private final EventService eventService;
    private final EventCancellationService cancellationService;
    private final AuditLogService audit;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse createEvent(@Valid @RequestBody CreateEventRequest request,
                                     @AuthenticationPrincipal CustomUserDetails principal) {
        requireRole(principal, Role.ORGANISER, Role.ADMIN);
        return eventService.createEvent(request, principal.getId());
    }

    @GetMapping
    public PageResponse<EventResponse> getAllEvents(@RequestParam(required = false) String q,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to,
            @RequestParam(required = false) Boolean featured, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String category) {
        return eventService.getPublicEvents(q, from, to, featured, category, page, size);
    }

    @GetMapping("/{id}")
    public EventResponse getEventById(@PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return eventService.getEventById(id, principal == null ? null : principal.getId(),
                principal == null ? null : principal.getRole());
    }

    @GetMapping("/{id}/availability")
    public EventAvailabilityResponse availability(@PathVariable Long id) {
        EventResponse event = eventService.getEventById(id, null, null);
        long confirmed = eventService.getAvailabilityConfirmedSeats(id);
        return new EventAvailabilityResponse(id, event.maxCapacity(), confirmed,
                Math.max(0, event.maxCapacity() - confirmed), eventService.getWaitlistCount(id));
    }

    @PutMapping("/{id}")
    public EventResponse update(@PathVariable Long id, @Valid @RequestBody UpdateEventRequest request,
                                @AuthenticationPrincipal CustomUserDetails principal) {
        requireRole(principal, Role.ORGANISER);
        return eventService.update(id, principal.getId(), request);
    }

    @PatchMapping("/{id}/publish")
    @Transactional
    public EventResponse publish(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        requireRole(principal, Role.ORGANISER);
        EventResponse event = eventService.publish(id, principal.getId());
        audit.record(principal.getId(), "EVENT_SUBMITTED_FOR_REVIEW", "EVENT", id, java.util.Map.of());
        return event;
    }

    @PatchMapping("/{id}/unpublish")
    public EventResponse unpublish(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        requireRole(principal, Role.ORGANISER);
        return eventService.unpublish(id, principal.getId());
    }

    @PatchMapping("/{id}/cancel")
    @Transactional
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EventCancellationResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelEventRequest request,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        requireRole(principal, Role.ORGANISER);
        EventCancellationResponse response = cancellationService.start(id, principal.getId(), principal.getRole(), request.reason());
        audit.record(principal.getId(), "EVENT_CANCELLATION_STARTED", "EVENT", id, java.util.Map.of("reason", request.reason()));
        return response;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        eventService.delete(id, principal.getId(), principal.getRole());
    }

    private static void requireRole(CustomUserDetails principal, Role... roles) {
        if (principal == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required");
        for (Role role : roles) if (principal.getRole() == role) return;
        throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Access is denied");
    }
}
