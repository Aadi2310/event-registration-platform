package com.aadi.event_registration.audit.controller;

import com.aadi.event_registration.audit.dto.AuditLogResponse;
import com.aadi.event_registration.audit.service.AuditLogService;
import com.aadi.event_registration.common.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditLogController {
    private final AuditLogService auditLogs;

    @GetMapping
    public PageResponse<AuditLogResponse> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size, @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType) {
        return auditLogs.search(page, size, action, entityType);
    }
}
