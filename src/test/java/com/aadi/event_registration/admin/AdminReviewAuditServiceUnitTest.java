package com.aadi.event_registration.admin;

import com.aadi.event_registration.admin.dto.BanUserRequest;
import com.aadi.event_registration.admin.service.AdminEventService;
import com.aadi.event_registration.admin.service.AdminUserService;
import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.RefreshTokenRepository;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.review.dto.CreateReviewRequest;
import com.aadi.event_registration.review.entity.EventReview;
import com.aadi.event_registration.review.entity.ReviewStatus;
import com.aadi.event_registration.review.repository.EventReviewRepository;
import com.aadi.event_registration.review.service.ReviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminReviewAuditServiceUnitTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void adminEventQueriesClampPageSizeAndSelectTheExpectedQueue() {
        EventRepository events = mock(EventRepository.class);
        when(events.findAdminEvents(eq(true), eq("PUBLISHED"), eq(12L), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(events.findByFlaggedTrue(any(Pageable.class))).thenReturn(Page.empty());
        when(events.findByStatusAndFlaggedFalse(eq(EventStatus.PENDING_REVIEW), any(Pageable.class)))
                .thenReturn(Page.empty());
        AdminEventService service = new AdminEventService(events);

        service.list(true, EventStatus.PUBLISHED, 12L, -4, 500);
        service.moderationQueue(true, -1, 0);
        service.moderationQueue(false, 0, 20);

        verify(events).findAdminEvents(eq(true), eq("PUBLISHED"), eq(12L),
                eq(PageRequest.of(0, 100, Sort.by(Sort.Order.desc("createdAt")))));
        verify(events).findByFlaggedTrue(eq(PageRequest.of(0, 1, Sort.by(Sort.Order.desc("created_at")))));
        verify(events).findByStatusAndFlaggedFalse(eq(EventStatus.PENDING_REVIEW),
                eq(PageRequest.of(0, 20, Sort.by(Sort.Order.desc("created_at")))));
    }

    @Test
    void banningAndUnbanningUsersApplyPolicyAndRevokeRefreshTokens() {
        UserRepository users = mock(UserRepository.class);
        RefreshTokenRepository refresh = mock(RefreshTokenRepository.class);
        AuditLogService audit = mock(AuditLogService.class);
        User actor = user(1L, Role.ADMIN);
        User target = user(2L, Role.ATTENDEE);
        when(users.findById(1L)).thenReturn(Optional.of(actor));
        when(users.findById(2L)).thenReturn(Optional.of(target));
        AdminUserService service = new AdminUserService(users, refresh, audit, CLOCK);

        var response = service.ban(1L, 2L, new BanUserRequest("  policy breach  ", CLOCK.instant().plusSeconds(60)));

        assertEquals("policy breach", response.banReason());
        assertEquals(CLOCK.instant(), response.bannedAt());
        verify(users).save(target);
        verify(refresh).revokeAllForUser(2L, CLOCK.instant());
        verify(audit).record(eq(1L), eq("USER_BANNED"), eq("USER"), eq(2L),
                eq(Map.of("reason", "policy breach", "until", CLOCK.instant().plusSeconds(60).toString())));

        target.setBannedAt(CLOCK.instant());
        var unbanned = service.unban(1L, 2L);
        assertNull(unbanned.bannedAt());
        verify(audit).record(1L, "USER_UNBANNED", "USER", 2L, Map.of());
    }

    @Test
    void banningRejectsSelfAdminAndPastExpiry() {
        UserRepository users = mock(UserRepository.class);
        User admin = user(1L, Role.ADMIN);
        User otherAdmin = user(2L, Role.ADMIN);
        when(users.findById(1L)).thenReturn(Optional.of(admin));
        when(users.findById(2L)).thenReturn(Optional.of(otherAdmin));
        AdminUserService service = new AdminUserService(users, mock(RefreshTokenRepository.class),
                mock(AuditLogService.class), CLOCK);

        assertEquals("SELF_BAN_NOT_ALLOWED", assertThrows(ApiException.class,
                () -> service.ban(1L, 1L, new BanUserRequest("reason", null))).getCode());
        assertEquals("ADMIN_BAN_NOT_ALLOWED", assertThrows(ApiException.class,
                () -> service.ban(1L, 2L, new BanUserRequest("reason", null))).getCode());
        User attendee = user(3L, Role.ATTENDEE);
        when(users.findById(3L)).thenReturn(Optional.of(attendee));
        ApiException past = assertThrows(ApiException.class,
                () -> service.ban(1L, 3L, new BanUserRequest("reason", CLOCK.instant())));
        assertEquals(HttpStatus.BAD_REQUEST, past.getStatus());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.unban(1L, 99L)).getCode());
    }

    @Test
    void auditRecordIncludesTraceAndSearchBuildsOptionalFilters() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectMapper mapper = new ObjectMapper();
        AuditLogService audit = new AuditLogService(jdbc, mapper, CLOCK);
        audit.record(4L, "EVENT_APPROVED", "EVENT", 12L, Map.of("ok", true));
        verify(jdbc).update(contains("insert into audit_logs"), eq(4L), eq("EVENT_APPROVED"), eq("EVENT"),
                eq("12"), eq("{\"ok\":true}"), isNull(), eq(CLOCK.instant()));

        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        var page = audit.search(-3, 500, " EVENT_APPROVED ", " EVENT ");
        assertEquals(0, page.page());
        assertEquals(100, page.size());
        assertEquals(0, page.totalElements());
        verify(jdbc).query(contains("action=? and entity_type=?"), any(RowMapper.class),
                eq(new Object[]{"EVENT_APPROVED", "EVENT", 100, 0L}));
        verify(jdbc).queryForObject(contains("action=? and entity_type=?"), eq(Long.class),
                eq(new Object[]{"EVENT_APPROVED", "EVENT"}));
    }

    @Test
    void reviewSubmissionRequiresCompletedEventAndCheckedInAttendee() {
        EventRepository events = mock(EventRepository.class);
        EventReviewRepository reviews = mock(EventReviewRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(events.findById(8L)).thenReturn(Optional.of(event(EventStatus.PUBLISHED)));
        ReviewService service = reviewService(reviews, events, mock(UserRepository.class), jdbc, mock(AuditLogService.class));
        assertEquals("EVENT_NOT_COMPLETED", assertThrows(ApiException.class,
                () -> service.create(8L, 2L, new CreateReviewRequest(5, "Nice"))).getCode());

        when(events.findById(8L)).thenReturn(Optional.of(event(EventStatus.COMPLETED)));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(8L), eq(2L))).thenReturn(false);
        assertEquals("REVIEW_NOT_ELIGIBLE", assertThrows(ApiException.class,
                () -> service.create(8L, 2L, new CreateReviewRequest(5, "Nice"))).getCode());
    }

    @Test
    void reviewSubmissionTrimsCommentAndMapsDuplicates() {
        EventRepository events = mock(EventRepository.class);
        EventReviewRepository reviews = mock(EventReviewRepository.class);
        UserRepository users = mock(UserRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditLogService audit = mock(AuditLogService.class);
        when(events.findById(8L)).thenReturn(Optional.of(event(EventStatus.COMPLETED)));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(8L), eq(2L))).thenReturn(true);
        when(reviews.existsByEvent_IdAndUser_Id(8L, 2L)).thenReturn(false);
        when(users.findById(2L)).thenReturn(Optional.of(user(2L, Role.ATTENDEE)));
        when(reviews.saveAndFlush(any())).thenAnswer(invocation -> {
            EventReview review = invocation.getArgument(0); review.setId(55L); return review;
        });
        ReviewService service = reviewService(reviews, events, users, jdbc, audit);

        var result = service.create(8L, 2L, new CreateReviewRequest(4, "  Helpful  "));

        assertEquals(ReviewStatus.PENDING, result.status());
        assertEquals("Helpful", result.comment());
        verify(audit).record(eq(2L), eq("REVIEW_SUBMITTED"), eq("EVENT_REVIEW"), eq(55L), anyMap());

        doThrow(new DataIntegrityViolationException("duplicate")).when(reviews).saveAndFlush(any());
        assertEquals("REVIEW_ALREADY_EXISTS", assertThrows(ApiException.class,
                () -> service.create(8L, 2L, new CreateReviewRequest(4, "again"))).getCode());
    }

    @Test
    void reviewModerationHandlesMissingReasonAndBothDecisions() {
        EventReviewRepository reviews = mock(EventReviewRepository.class);
        UserRepository users = mock(UserRepository.class);
        AuditLogService audit = mock(AuditLogService.class);
        User moderator = user(3L, Role.ADMIN);
        EventReview review = new EventReview();
        review.setId(9L); review.setEvent(event(EventStatus.COMPLETED));
        review.setUser(user(2L, Role.ATTENDEE)); review.setRating(5); review.setStatus(ReviewStatus.PENDING);
        when(reviews.findByIdAndStatus(9L, ReviewStatus.PENDING)).thenReturn(Optional.of(review));
        when(users.findById(3L)).thenReturn(Optional.of(moderator));
        when(reviews.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ReviewService service = reviewService(reviews, mock(EventRepository.class), users,
                mock(JdbcTemplate.class), audit);

        assertEquals("VALIDATION_FAILED", assertThrows(ApiException.class,
                () -> service.moderate(9L, 3L, false, " ")).getCode());
        assertEquals(ReviewStatus.APPROVED, service.moderate(9L, 3L, true, null).status());
        review.setStatus(ReviewStatus.PENDING);
        var rejected = service.moderate(9L, 3L, false, "  off topic ");
        assertEquals(ReviewStatus.REJECTED, rejected.status());
        assertEquals("off topic", rejected.moderationReason());
        verify(audit).record(eq(3L), eq("REVIEW_APPROVED"), eq("EVENT_REVIEW"), eq(9L), anyMap());
        verify(audit).record(eq(3L), eq("REVIEW_REJECTED"), eq("EVENT_REVIEW"), eq(9L), anyMap());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.moderate(100L, 3L, true, null)).getCode());
    }

    @Test
    void reviewListingRejectsMissingEventAndReturnsPagedApprovedQueue() {
        EventRepository events = mock(EventRepository.class);
        EventReviewRepository reviews = mock(EventReviewRepository.class);
        when(events.existsById(8L)).thenReturn(true, false);
        when(reviews.findByEvent_IdAndStatus(eq(8L), eq(ReviewStatus.APPROVED), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(reviews.findByStatus(eq(ReviewStatus.PENDING), any(Pageable.class))).thenReturn(Page.empty());
        ReviewService service = reviewService(reviews, events, mock(UserRepository.class),
                mock(JdbcTemplate.class), mock(AuditLogService.class));

        assertEquals(0, service.publicReviews(8L, -2, 200).content().size());
        assertEquals(0, service.queue(0, 20).content().size());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.publicReviews(8L, 0, 20)).getCode());
        verify(reviews).findByEvent_IdAndStatus(eq(8L), eq(ReviewStatus.APPROVED),
                eq(PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "createdAt"))));
    }

    private static ReviewService reviewService(EventReviewRepository reviews, EventRepository events,
            UserRepository users, JdbcTemplate jdbc, AuditLogService audit) {
        return new ReviewService(reviews, events, users, jdbc, audit, CLOCK);
    }

    private static Event event(EventStatus status) {
        var event = new Event();
        event.setId(8L); event.setTitle("Event"); event.setStatus(status); return event;
    }

    private static User user(Long id, Role role) {
        return User.builder().id(id).name("Person").email("person" + id + "@example.test")
                .role(role).isActive(true).createdAt(CLOCK.instant()).build();
    }
}
