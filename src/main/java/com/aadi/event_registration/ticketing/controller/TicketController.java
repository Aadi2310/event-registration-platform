package com.aadi.event_registration.ticketing.controller;

import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.security.CustomUserDetails;
import com.aadi.event_registration.ticketing.dto.CheckInResponse;
import com.aadi.event_registration.ticketing.dto.TicketView;
import com.aadi.event_registration.ticketing.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TicketController {
    private final TicketService ticketService;

    @GetMapping("/api/tickets/{token}")
    public TicketView get(@PathVariable String token, @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return ticketService.get(token, principal.getId(), principal.getRole());
    }

    @PostMapping("/api/tickets/{token}/checkin")
    public CheckInResponse checkIn(@PathVariable String token,
                                   @AuthenticationPrincipal CustomUserDetails principal) {
        requireAuthenticated(principal);
        return ticketService.checkIn(token, principal.getId(), principal.getRole());
    }

    private static void requireAuthenticated(CustomUserDetails principal) {
        if (principal == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required");
    }
}
