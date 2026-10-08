package com.aadi.event_registration.event.dto.response;

public record EventCancellationResponse(Long eventId, String status, boolean processing) {}
