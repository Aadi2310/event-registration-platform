package com.aadi.event_registration.event.controller;

import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.service.EventService;
import com.aadi.event_registration.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organiser/events")
@RequiredArgsConstructor
public class OrganiserEventController {
    private final EventService eventService;

    @GetMapping
    public PageResponse<EventResponse> getOwnEvents(@AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(required = false) EventStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (principal == null || principal.getRole() != com.aadi.event_registration.common.enums.Role.ORGANISER) {
            throw new ApiException(principal == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN,
                    principal == null ? "UNAUTHENTICATED" : "ACCESS_DENIED", "Access is denied");
        }
        return eventService.getOrganiserEvents(principal.getId(), status, page, size);
    }
}
