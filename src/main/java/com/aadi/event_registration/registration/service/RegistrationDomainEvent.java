package com.aadi.event_registration.registration.service;

public record RegistrationDomainEvent(Type type, Long registrationId) {
    public enum Type { REGISTRATION_CONFIRMED, WAITLIST_JOINED, WAITLIST_PROMOTED }
}
