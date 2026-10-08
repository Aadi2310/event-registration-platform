package com.aadi.event_registration.event.dto.response;

public record EventAvailabilityResponse(Long eventId, int capacity, long confirmedSeats,
                                        long remainingSeats, long waitlistedRegistrations) {}
