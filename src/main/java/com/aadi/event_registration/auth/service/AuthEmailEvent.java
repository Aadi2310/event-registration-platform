package com.aadi.event_registration.auth.service;

public record AuthEmailEvent(String recipient, String subject, String template, String link) {}
