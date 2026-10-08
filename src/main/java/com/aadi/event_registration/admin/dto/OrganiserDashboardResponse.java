package com.aadi.event_registration.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record OrganiserDashboardResponse(BigDecimal totalRevenue, long activeTickets, BigDecimal averageRating,
        long reviewCount, long eventViews, long registrationStarts, long confirmedRegistrations,
        BigDecimal conversionRate, List<DailySales> salesTrend,
        List<TrafficSource> trafficSources, List<RecentRegistration> recentRegistrations) {
    public record DailySales(LocalDate day, BigDecimal amount) {}
    public record TrafficSource(String source, long views) {}
    public record RecentRegistration(Long id, String attendeeName, String attendeeEmail, String eventTitle,
                                     BigDecimal amount, String status, LocalDate registeredDate) {}
}
