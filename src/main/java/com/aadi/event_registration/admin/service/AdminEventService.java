package com.aadi.event_registration.admin.service;

import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.repository.EventRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminEventService {
    private final EventRepository events;

    public AdminEventService(EventRepository events) {
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> list(boolean includeDeleted, EventStatus status, Long organiserId,
                                            int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.desc("createdAt")));
        var result = events.findAdminEvents(includeDeleted, status == null ? null : status.name(), organiserId, pageable);
        return PageResponse.from(result, EventResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> moderationQueue(boolean flagged, int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.desc("created_at")));
        var result = flagged ? events.findByFlaggedTrue(pageable)
                : events.findByStatusAndFlaggedFalse(EventStatus.PENDING_REVIEW, pageable);
        return PageResponse.from(result, EventResponse::from);
    }
}
