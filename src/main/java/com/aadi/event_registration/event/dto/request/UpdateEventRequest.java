package com.aadi.event_registration.event.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.Instant;

public record UpdateEventRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 10_000) String description,
        @NotBlank @Size(max = 300) String venue,
        @NotNull Instant eventDateTime,
        @NotNull Instant endDate,
        @NotNull @Min(1) @Max(100_000) Integer maxCapacity,
        @NotNull @Min(0) @Max(1000) Integer waitlistCap,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal ticketPrice,
        @Size(max = 60) String category,
        @Size(max = 2000) @Pattern(regexp = "^$|https?://[^\\s]+") String coverImageUrl
) {
    public UpdateEventRequest(String title, String description, String venue, Instant eventDateTime, Instant endDate,
            Integer maxCapacity, Integer waitlistCap, BigDecimal ticketPrice) {
        this(title, description, venue, eventDateTime, endDate, maxCapacity, waitlistCap, ticketPrice, null, null);
    }
}
