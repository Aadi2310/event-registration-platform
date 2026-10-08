package com.aadi.event_registration.admin.dto;

import com.aadi.event_registration.common.enums.EventStatus;

import java.math.BigDecimal;

public record EventStatsResponse(Long eventId, String title, EventStatus status, int maxCapacity,
        long confirmedRegistrations, long confirmedSeats, long waitlistCount, long cancelledCount,
        long ticketsIssued, long ticketsUsed, BigDecimal checkInRate, BigDecimal occupancyRate) {}
