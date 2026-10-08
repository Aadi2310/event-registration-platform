package com.aadi.event_registration.analytics.controller;

import com.aadi.event_registration.admin.dto.OrganiserDashboardResponse;
import com.aadi.event_registration.analytics.service.OrganiserDashboardService;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organiser/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ORGANISER')")
public class OrganiserDashboardController {
    private final OrganiserDashboardService dashboard;
    @GetMapping
    public OrganiserDashboardResponse get(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null || principal.getRole() != Role.ORGANISER)
            throw new ApiException(principal == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN,
                    principal == null ? "UNAUTHENTICATED" : "ACCESS_DENIED", "Access is denied");
        return dashboard.get(principal.getId());
    }
}
