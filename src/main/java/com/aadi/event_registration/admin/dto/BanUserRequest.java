package com.aadi.event_registration.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record BanUserRequest(@NotBlank @Size(max = 500) String reason, Instant until) {}
