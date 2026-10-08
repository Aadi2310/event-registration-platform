package com.aadi.event_registration.analytics.controller;

import com.aadi.event_registration.analytics.dto.TrackEventRequest;
import com.aadi.event_registration.analytics.service.EventAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics/events/{eventId}")
@RequiredArgsConstructor
public class EventAnalyticsController {
    private final EventAnalyticsService analytics;

    @PostMapping("/view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void view(@PathVariable Long eventId, @Valid @RequestBody TrackEventRequest request) {
        analytics.track(eventId, request, EventAnalyticsService.Action.VIEW);
    }

    @PostMapping("/registration-start")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void registrationStart(@PathVariable Long eventId, @Valid @RequestBody TrackEventRequest request) {
        analytics.track(eventId, request, EventAnalyticsService.Action.REGISTRATION_START);
    }
}
