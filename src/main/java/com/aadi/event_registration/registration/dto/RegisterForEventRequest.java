package com.aadi.event_registration.registration.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RegisterForEventRequest(@Valid @Size(max = 9) List<@Valid TeamMemberRequest> members) {
    public RegisterForEventRequest {
        members = members == null ? List.of() : List.copyOf(members);
    }
}
