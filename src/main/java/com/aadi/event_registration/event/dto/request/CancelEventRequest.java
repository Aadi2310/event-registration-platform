package com.aadi.event_registration.event.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelEventRequest(@NotBlank @Size(min = 1, max = 500) String reason) {}
