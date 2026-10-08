package com.aadi.event_registration.auth.dto.response;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.common.enums.Role;

public record UserResponse(Long id, String name, String email, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
