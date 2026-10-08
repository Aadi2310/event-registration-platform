package com.aadi.event_registration.audit.dto;

import java.time.Instant;

public record AuditLogResponse(Long id, Long actorId, String action, String entityType,
                               String entityId, String details, String traceId, Instant createdAt) {}
