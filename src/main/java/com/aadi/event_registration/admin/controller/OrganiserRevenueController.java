package com.aadi.event_registration.admin.controller;

import com.aadi.event_registration.admin.dto.RevenueResponse;
import com.aadi.event_registration.admin.service.AnalyticsService;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organiser/revenue")
@RequiredArgsConstructor
public class OrganiserRevenueController {
    private final AnalyticsService analytics;

    @GetMapping
    public RevenueResponse revenue(@AuthenticationPrincipal CustomUserDetails principal) {
        if (principal == null || principal.getRole() != Role.ORGANISER) {
            throw new ApiException(principal == null ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN,
                    principal == null ? "UNAUTHENTICATED" : "ACCESS_DENIED", "Access is denied");
        }
        return analytics.revenue(principal.getId());
    }
}
