package com.aadi.event_registration.admin.service;

import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.RefreshTokenRepository;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.admin.dto.AdminUserResponse;
import com.aadi.event_registration.admin.dto.BanUserRequest;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;

@Service
public class AdminUserService {
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final AuditLogService audit;
    private final Clock clock;

    public AdminUserService(UserRepository users, RefreshTokenRepository refreshTokens, AuditLogService audit, Clock clock) {
        this.users = users; this.refreshTokens = refreshTokens; this.audit = audit; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(String query, int page, int size) {
        var result = users.searchUsers(query == null || query.isBlank() ? null : query.trim(),
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.from(result, user -> AdminUserResponse.from(user, clock.instant()));
    }

    @Transactional
    public AdminUserResponse ban(Long actorId, Long userId, BanUserRequest request) {
        User actor = users.findById(actorId).orElseThrow(() -> notFound());
        User target = users.findById(userId).orElseThrow(() -> notFound());
        if (actorId.equals(userId)) throw conflict("SELF_BAN_NOT_ALLOWED", "You cannot ban your own account");
        if (target.getRole() == Role.ADMIN) throw conflict("ADMIN_BAN_NOT_ALLOWED", "Administrator accounts cannot be banned through this endpoint");
        var now = clock.instant();
        if (request.until() != null && !request.until().isAfter(now))
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Ban expiry must be in the future");
        target.setBannedAt(now); target.setBannedUntil(request.until()); target.setBanReason(request.reason().trim());
        target.setBannedBy(actor);
        users.save(target);
        refreshTokens.revokeAllForUser(userId, now);
        audit.record(actorId, "USER_BANNED", "USER", userId, Map.of("reason", request.reason().trim(),
                "until", request.until() == null ? "PERMANENT" : request.until().toString()));
        return AdminUserResponse.from(target, now);
    }

    @Transactional
    public AdminUserResponse unban(Long actorId, Long userId) {
        User target = users.findById(userId).orElseThrow(() -> notFound());
        target.setBannedAt(null); target.setBannedUntil(null); target.setBanReason(null); target.setBannedBy(null);
        users.save(target);
        audit.record(actorId, "USER_UNBANNED", "USER", userId, Map.of());
        return AdminUserResponse.from(target, clock.instant());
    }

    private static ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"); }
    private static ApiException conflict(String code, String message) { return new ApiException(HttpStatus.CONFLICT, code, message); }
}
