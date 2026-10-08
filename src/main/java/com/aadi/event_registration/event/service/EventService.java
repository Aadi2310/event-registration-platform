package com.aadi.event_registration.event.service;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.dto.request.CreateEventRequest;
import com.aadi.event_registration.event.dto.request.UpdateEventRequest;
import com.aadi.event_registration.event.dto.response.EventResponse;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.waitlist.service.WaitlistService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class EventService {
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final AppProperties properties;
    private final Clock clock;
    private final WaitlistService waitlist;

    public EventService(EventRepository eventRepository, UserRepository userRepository,
                        AppProperties properties, Clock clock, WaitlistService waitlist) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.properties = properties;
        this.clock = clock;
        this.waitlist = waitlist;
    }

    @Transactional
    public EventResponse createEvent(CreateEventRequest request, Long organiserId) {
        validateDates(request.eventDateTime(), request.endDate(), clock.instant());
        User organiser = userRepository.findById(organiserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));
        int waitlistCap = request.waitlistCap() == null ? properties.waitlist().defaultCap() : request.waitlistCap();
        if (waitlistCap > properties.waitlist().maxCap()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Waitlist capacity exceeds the configured maximum");
        }
        Event event = new Event();
        event.setTitle(request.title().trim());
        event.setDescription(trimToNull(request.description()));
        event.setCategory(request.category() == null || request.category().isBlank() ? "Other" : request.category().trim());
        event.setCoverImageUrl(trimToNull(request.coverImageUrl()));
        event.setVenue(request.venue().trim());
        event.setEventDateTime(request.eventDateTime());
        event.setEndDate(request.endDate());
        event.setMaxCapacity(request.maxCapacity());
        event.setWaitlistCap(waitlistCap);
        event.setTicketPrice(request.ticketPrice().setScale(2, java.math.RoundingMode.HALF_UP));
        event.setOrganiser(organiser);
        event.setStatus(EventStatus.DRAFT);
        event.setCreatedAt(clock.instant());
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> getPublicEvents(String query, Instant from, Instant to, Boolean featured,
                                                       int page, int size) {
        return getPublicEvents(query, from, to, featured, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> getPublicEvents(String query, Instant from, Instant to, Boolean featured,
                                                       String category, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("featured"), Sort.Order.asc("eventDateTime")));
        Page<Event> events = eventRepository.findPublicEvents(EventStatus.PUBLISHED, clock.instant(),
                query == null || query.isBlank() ? null : query.trim(), from, to, featured,
                category == null || category.isBlank() ? null : category.trim(), pageable);
        return PageResponse.from(events, EventResponse::from);
    }

    @Transactional(readOnly = true)
    public EventResponse getEventById(Long id, Long userId, Role userRole) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> notFound());
        boolean publicVisible = (event.getStatus() == EventStatus.PUBLISHED || event.getStatus() == EventStatus.COMPLETED)
                && !event.isSuppressed() && !event.isFlagged();
        boolean ownerOrAdmin = userRole == Role.ADMIN || (userRole == Role.ORGANISER && userId != null
                && event.getOrganiser().getId().equals(userId));
        if (!publicVisible && !ownerOrAdmin) throw notFound();
        return EventResponse.from(event);
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> getOrganiserEvents(Long organiserId, EventStatus status, int page, int size) {
        Pageable pageable = pageRequest(page, size, Sort.by(Sort.Order.asc("eventDateTime")));
        Page<Event> events = status == null ? eventRepository.findByOrganiser_Id(organiserId, pageable)
                : eventRepository.findByOrganiser_IdAndStatus(organiserId, status, pageable);
        return PageResponse.from(events, EventResponse::from);
    }

    @Transactional
    public EventResponse update(Long id, Long ownerId, UpdateEventRequest request) {
        Event event = lock(id);
        requireOwner(event, ownerId);
        if (event.getStatus() == EventStatus.DRAFT || event.getStatus() == EventStatus.REJECTED) {
            validateDates(request.eventDateTime(), request.endDate(), clock.instant());
            event.setTitle(request.title().trim());
            event.setDescription(trimToNull(request.description()));
            if (request.category() != null && !request.category().isBlank()) event.setCategory(request.category().trim());
            if (request.coverImageUrl() != null) event.setCoverImageUrl(trimToNull(request.coverImageUrl()));
            event.setVenue(request.venue().trim());
            event.setEventDateTime(request.eventDateTime());
            event.setEndDate(request.endDate());
            event.setTicketPrice(request.ticketPrice().setScale(2, java.math.RoundingMode.HALF_UP));
        } else if (event.getStatus() == EventStatus.PUBLISHED) {
            if (!event.getEventDateTime().equals(request.eventDateTime())
                    || !event.getEndDate().equals(request.endDate())
                    || event.getTicketPrice().compareTo(request.ticketPrice()) != 0) {
                throw conflict("FIELD_LOCKED", "Published event dates and price cannot be changed");
            }
            event.setTitle(request.title().trim());
            event.setDescription(trimToNull(request.description()));
            event.setVenue(request.venue().trim());
            if (request.category() != null && !request.category().isBlank()) event.setCategory(request.category().trim());
            if (request.coverImageUrl() != null) event.setCoverImageUrl(trimToNull(request.coverImageUrl()));
            if (request.maxCapacity() < eventRepository.countConfirmedSeats(id)) {
                throw conflict("CAPACITY_BELOW_CONFIRMED", "Capacity cannot be below confirmed seats");
            }
        } else {
            throw conflict("FIELD_LOCKED", "Event fields are locked in the current state");
        }
        if (request.waitlistCap() > properties.waitlist().maxCap()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Waitlist capacity exceeds the configured maximum");
        }
        int oldCapacity = event.getMaxCapacity();
        event.setMaxCapacity(request.maxCapacity());
        event.setWaitlistCap(request.waitlistCap());
        event.setUpdatedAt(clock.instant());
        if (event.getStatus() == EventStatus.PUBLISHED && request.maxCapacity() > oldCapacity) {
            waitlist.promoteWhilePossible(event);
        }
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse publish(Long id, Long ownerId) {
        Event event = lock(id);
        requireOwner(event, ownerId);
        if (event.getStatus() != EventStatus.DRAFT && event.getStatus() != EventStatus.REJECTED)
            throw conflict("INVALID_STATE_TRANSITION", "Only draft or rejected events can be submitted for review");
        validateDates(event.getEventDateTime(), event.getEndDate(), clock.instant());
        if (event.getTitle() == null || event.getTitle().isBlank() || event.getVenue() == null || event.getVenue().isBlank()) {
            throw conflict("INVALID_STATE_TRANSITION", "Title and venue are required before publishing");
        }
        event.setStatus(EventStatus.PENDING_REVIEW);
        event.setModerationSubmittedAt(clock.instant());
        event.setModerationReviewedAt(null);
        event.setModerationReviewer(null);
        event.setModerationReason(null);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse approve(Long id, Long moderatorId) {
        Event event = lock(id);
        if (event.getStatus() != EventStatus.PENDING_REVIEW)
            throw conflict("INVALID_STATE_TRANSITION", "Only events pending review can be approved");
        if (!event.getEventDateTime().isAfter(clock.instant()))
            throw conflict("EVENT_ALREADY_STARTED", "Events that have already started cannot be approved");
        User moderator = userRepository.findById(moderatorId).orElseThrow(EventService::notFound);
        event.setStatus(EventStatus.PUBLISHED);
        event.setModerationReviewer(moderator);
        event.setModerationReviewedAt(clock.instant());
        event.setModerationReason(null);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse reject(Long id, Long moderatorId, String reason) {
        Event event = lock(id);
        if (event.getStatus() != EventStatus.PENDING_REVIEW)
            throw conflict("INVALID_STATE_TRANSITION", "Only events pending review can be rejected");
        User moderator = userRepository.findById(moderatorId).orElseThrow(EventService::notFound);
        if (reason == null || reason.isBlank())
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "A rejection reason is required");
        event.setStatus(EventStatus.REJECTED);
        event.setModerationReviewer(moderator);
        event.setModerationReviewedAt(clock.instant());
        event.setModerationReason(reason.trim());
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse flag(Long id, Long moderatorId, String reason) {
        Event event = lock(id);
        if (reason == null || reason.isBlank())
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "A flag reason is required");
        User moderator = userRepository.findById(moderatorId).orElseThrow(EventService::notFound);
        event.setFlagged(true);
        event.setFlagReason(reason.trim());
        event.setFlaggedAt(clock.instant());
        event.setFlaggedBy(moderator);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse clearFlag(Long id) {
        Event event = lock(id);
        event.setFlagged(false);
        event.setFlagReason(null);
        event.setFlaggedAt(null);
        event.setFlaggedBy(null);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse unpublish(Long id, Long ownerId) {
        Event event = lock(id);
        requireOwner(event, ownerId);
        if (event.getStatus() != EventStatus.PUBLISHED) throw conflict("INVALID_STATE_TRANSITION", "Only published events can be unpublished");
        if (eventRepository.countActiveRegistrations(id) > 0) {
            throw conflict("HAS_ACTIVE_REGISTRATIONS", "Event has active registrations");
        }
        event.setStatus(EventStatus.DRAFT);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public void delete(Long id, Long userId, Role role) {
        Event event = lock(id);
        if (role != Role.ADMIN) requireOwner(event, userId);
        if (event.getStatus() == EventStatus.PUBLISHED || event.getStatus() == EventStatus.ONGOING) {
            throw conflict("INVALID_STATE_TRANSITION", "Published or ongoing events cannot be deleted");
        }
        event.setDeletedAt(clock.instant());
        event.setUpdatedAt(clock.instant());
        eventRepository.save(event);
    }

    @Transactional
    public EventResponse setFeatured(Long id, boolean featured) {
        Event event = lock(id);
        event.setFeatured(featured);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public EventResponse setSuppressed(Long id, boolean suppressed) {
        Event event = lock(id);
        event.setSuppressed(suppressed);
        event.setUpdatedAt(clock.instant());
        return EventResponse.from(eventRepository.save(event));
    }

    @Transactional
    public void advanceLifecycle() {
        Instant now = clock.instant();
        for (Event event : eventRepository.findByStatusAndEventDateTimeLessThanEqual(EventStatus.PUBLISHED, now)) {
            event.setStatus(EventStatus.ONGOING);
            event.setUpdatedAt(now);
            eventRepository.save(event);
            eventRepository.expireWaitlistAtStart(event.getId(), now);
        }
        for (Event event : eventRepository.findByStatusAndEndDateLessThanEqual(EventStatus.ONGOING, now)) {
            event.setStatus(EventStatus.COMPLETED);
            event.setUpdatedAt(now);
            eventRepository.save(event);
        }
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long eventId, Long userId) {
        return eventRepository.findById(eventId).map(e -> e.getOrganiser().getId().equals(userId)).orElse(false);
    }

    @Transactional(readOnly = true)
    public long getAvailabilityConfirmedSeats(Long eventId) {
        return eventRepository.countConfirmedSeats(eventId);
    }

    @Transactional(readOnly = true)
    public long getWaitlistCount(Long eventId) {
        return eventRepository.countWaitlisted(eventId);
    }

    private Event lock(Long id) {
        return eventRepository.findByIdForUpdate(id).orElseThrow(EventService::notFound);
    }

    private void requireOwner(Event event, Long userId) {
        if (!event.getOrganiser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_EVENT_OWNER", "You do not own this event");
        }
    }

    private static void validateDates(Instant start, Instant end, Instant now) {
        if (start == null || !start.isAfter(now) || end == null || !end.isAfter(start)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Event dates must be future dates and end after start");
        }
    }

    private static Pageable pageRequest(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), sort);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
