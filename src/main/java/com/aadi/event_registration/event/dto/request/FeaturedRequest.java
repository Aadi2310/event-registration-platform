package com.aadi.event_registration.event.dto.request;

import jakarta.validation.constraints.NotNull;

public record FeaturedRequest(@NotNull Boolean featured) {}
