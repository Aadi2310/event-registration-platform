package com.aadi.event_registration.analytics.service;

import com.aadi.event_registration.admin.dto.OrganiserDashboardResponse;
import com.aadi.event_registration.admin.service.AnalyticsService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrganiserDashboardService {
    private final JdbcTemplate jdbc;
    private final AnalyticsService analytics;
    private final Clock clock;

    public OrganiserDashboardService(JdbcTemplate jdbc, AnalyticsService analytics, Clock clock) {
        this.jdbc = jdbc; this.analytics = analytics; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OrganiserDashboardResponse get(Long organiserId) {
        var revenue = analytics.revenue(organiserId);
        Long activeTickets = jdbc.queryForObject("select count(*) from tickets t join registrations r on r.id=t.registration_id join events e on e.id=r.event_id where e.organiser_id=? and t.status in ('CONFIRMED','USED')",
                Long.class, organiserId);
        Object[] rating = jdbc.queryForObject("select avg(rv.rating),count(rv.id) from event_reviews rv join events e on e.id=rv.event_id where e.organiser_id=? and rv.status='APPROVED'",
                (rs, row) -> new Object[]{rs.getBigDecimal(1), rs.getLong(2)}, organiserId);
        long reviewCount = (Long) rating[1];
        BigDecimal averageRating = rating[0] == null ? BigDecimal.ZERO.setScale(2) : ((BigDecimal) rating[0]).setScale(2, RoundingMode.HALF_UP);
        long[] funnel = jdbc.queryForObject("select coalesce(sum(a.views),0),coalesce(sum(a.registration_starts),0) from event_analytics_daily a join events e on e.id=a.event_id where e.organiser_id=?",
                (rs, row) -> new long[]{rs.getLong(1), rs.getLong(2)}, organiserId);
        long views = funnel[0], registrationStarts = funnel[1];
        Long confirmed = jdbc.queryForObject("select count(*) from registrations r join events e on e.id=r.event_id where e.organiser_id=? and r.status='CONFIRMED'",
                Long.class, organiserId);
        BigDecimal conversion = views == 0 ? BigDecimal.ZERO.setScale(4)
                : BigDecimal.valueOf(confirmed == null ? 0 : confirmed).divide(BigDecimal.valueOf(views), 4, RoundingMode.HALF_UP);

        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC), from = today.minusDays(29);
        Map<LocalDate, BigDecimal> sales = new HashMap<>();
        jdbc.query("select date(r.confirmed_at) day,sum(r.amount_paid) amount from registrations r join events e on e.id=r.event_id where e.organiser_id=? and r.status='CONFIRMED' and r.confirmed_at>=? group by date(r.confirmed_at)",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> sales.put(rs.getDate("day").toLocalDate(), rs.getBigDecimal("amount")), organiserId, from);
        List<OrganiserDashboardResponse.DailySales> trend = from.datesUntil(today.plusDays(1))
                .map(day -> new OrganiserDashboardResponse.DailySales(day, sales.getOrDefault(day, BigDecimal.ZERO.setScale(2))))
                .toList();
        List<OrganiserDashboardResponse.TrafficSource> traffic = jdbc.query("select a.source,sum(a.views) views from event_analytics_daily a join events e on e.id=a.event_id where e.organiser_id=? and a.event_day>=? group by a.source order by views desc",
                (rs, row) -> new OrganiserDashboardResponse.TrafficSource(rs.getString("source"), rs.getLong("views")), organiserId, from);
        List<OrganiserDashboardResponse.RecentRegistration> recent = jdbc.query("select r.id,u.name,u.email,e.title,r.amount_paid,r.status,date(r.registered_at) registered_date from registrations r join events e on e.id=r.event_id join users u on u.id=r.user_id where e.organiser_id=? order by r.registered_at desc limit 10",
                (rs, row) -> new OrganiserDashboardResponse.RecentRegistration(rs.getLong("id"), rs.getString("name"),
                        rs.getString("email"), rs.getString("title"), rs.getBigDecimal("amount_paid"),
                        rs.getString("status"), rs.getDate("registered_date").toLocalDate()), organiserId);
        return new OrganiserDashboardResponse(revenue.totalRevenue(), activeTickets == null ? 0 : activeTickets,
                averageRating, reviewCount, views, registrationStarts, confirmed == null ? 0 : confirmed,
                conversion, trend, traffic, recent);
    }
}
