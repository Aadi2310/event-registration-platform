package com.aadi.event_registration.ticketing.dto;

import java.time.Instant;

public record CheckInResponse(String result, String holderName, Instant checkedInAt) {}
