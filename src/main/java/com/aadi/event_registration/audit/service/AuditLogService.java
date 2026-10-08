package com.aadi.event_registration.audit.service;

import com.aadi.event_registration.audit.dto.AuditLogResponse;
import com.aadi.event_registration.common.dto.PageResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

@Service
public class AuditLogService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Clock clock;

    public AuditLogService(JdbcTemplate jdbc, ObjectMapper mapper, Clock clock) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.clock = clock;
    }

    public void record(Long actorId, String action, String entityType, Object entityId, Map<String, ?> details) {
        try {
            String json = details == null ? null : mapper.writeValueAsString(details);
            jdbc.update("insert into audit_logs(actor_id,action,entity_type,entity_id,details,trace_id,created_at) values(?,?,?,?,?,?,?)",
                    actorId, action, entityType, entityId == null ? null : entityId.toString(), json,
                    MDC.get("traceId"), clock.instant());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize audit details", e);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(int page, int size, String action, String entityType) {
        int safePage = Math.max(0, page), safeSize = Math.min(Math.max(1, size), 100);
        String actionFilter = blankToNull(action), entityFilter = blankToNull(entityType);
        StringBuilder where = new StringBuilder(" where 1=1");
        List<Object> filters = new ArrayList<>();
        if (actionFilter != null) { where.append(" and action=?"); filters.add(actionFilter); }
        if (entityFilter != null) { where.append(" and entity_type=?"); filters.add(entityFilter); }
        String select = "select id,actor_id,action,entity_type,entity_id,cast(details as char) details,trace_id,created_at from audit_logs";
        var rows = jdbc.query(select + where + " order by created_at desc,id desc limit ? offset ?",
                (rs, n) -> new AuditLogResponse(rs.getLong("id"), (Long) rs.getObject("actor_id"),
                rs.getString("action"), rs.getString("entity_type"), rs.getString("entity_id"),
                rs.getString("details"), rs.getString("trace_id"), rs.getTimestamp("created_at").toInstant()),
                append(filters, safeSize, (long) safePage * safeSize));
        Long total = jdbc.queryForObject("select count(*) from audit_logs" + where, Long.class, filters.toArray());
        long count = total == null ? 0 : total;
        return new PageResponse<>(rows, safePage, safeSize, count, (int) Math.ceil(count / (double) safeSize));
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static Object[] append(List<Object> values, Object... tail) {
        List<Object> all = new ArrayList<>(values); java.util.Collections.addAll(all, tail); return all.toArray();
    }
}
