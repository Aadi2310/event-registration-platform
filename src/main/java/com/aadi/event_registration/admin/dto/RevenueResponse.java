package com.aadi.event_registration.admin.dto;

import java.math.BigDecimal;
import java.util.List;

public record RevenueResponse(Long organiserId, String currency, BigDecimal grossRevenue,
        BigDecimal retainedCancellationFees, BigDecimal totalRevenue, List<EventRevenue> perEvent) {
    public record EventRevenue(Long eventId, String title, long confirmedSeats, BigDecimal grossRevenue) {}
}
