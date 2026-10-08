package com.aadi.event_registration.admin.controller;

import com.aadi.event_registration.admin.dto.RevenueResponse;
import com.aadi.event_registration.admin.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/organisers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminAnalyticsController {
    private final AnalyticsService analytics;

    @GetMapping("/{id}/revenue")
    public RevenueResponse revenue(@PathVariable Long id) {
        return analytics.revenue(id);
    }
}
