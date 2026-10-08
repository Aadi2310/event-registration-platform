package com.aadi.event_registration.admin.dto;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.common.enums.Role;
import java.time.Instant;

public record AdminUserResponse(Long id, String name, String email, Role role, boolean active,
                                Instant createdAt, Instant bannedAt, Instant bannedUntil,
                                String banReason, boolean currentlyBanned) {
    public static AdminUserResponse from(User user, Instant now) {
        return new AdminUserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.isActive(),
                user.getCreatedAt(), user.getBannedAt(), user.getBannedUntil(), user.getBanReason(), user.isBannedAt(now));
    }
}
