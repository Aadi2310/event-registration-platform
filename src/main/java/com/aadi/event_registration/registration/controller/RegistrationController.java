package com.aadi.event_registration.registration.controller;

import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.registration.dto.CancelRegistrationResponse;
import com.aadi.event_registration.registration.dto.RegisterForEventRequest;
import com.aadi.event_registration.registration.dto.RegistrationResponse;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.service.RegistrationService;
import com.aadi.event_registration.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class RegistrationController {
    private final RegistrationService service;

    @PostMapping("/api/events/{eventId}/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@PathVariable Long eventId,
            @Valid @RequestBody(required = false) RegisterForEventRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return service.register(eventId, principal.getId(), principal.getRole(),
                request == null ? new RegisterForEventRequest(null) : request);
    }

    @DeleteMapping("/api/registrations/{id}")
    public CancelRegistrationResponse cancel(@PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return service.cancel(id, principal.getId(), principal.getRole());
    }

    @GetMapping("/api/registrations/me")
    public PageResponse<RegistrationResponse> mine(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return service.mine(principal.getId(), page, size);
    }

    @GetMapping("/api/registrations/{id}")
    public RegistrationResponse get(@PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return service.get(id, principal.getId(), principal.getRole());
    }

    @GetMapping("/api/events/{eventId}/registrations")
    public PageResponse<RegistrationResponse> attendees(@PathVariable Long eventId,
            @RequestParam(required = false) RegistrationStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return service.attendees(eventId, principal.getId(), principal.getRole(), status, page, size);
    }

    private static void requireAuthenticated(CustomUserDetails principal) {
        if (principal == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required");
    }
}
