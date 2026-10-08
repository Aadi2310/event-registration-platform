package com.aadi.event_registration.analytics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TrackEventRequest(@NotBlank @Size(max = 128) String visitorId,
                                @Size(max = 32) String source) {}
