package com.aadi.event_registration.registration.service;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.dto.PageResponse;
import com.aadi.event_registration.common.enums.EventStatus;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.common.exception.ApiException;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.event.repository.EventRepository;
import com.aadi.event_registration.registration.dto.*;
import com.aadi.event_registration.registration.entity.*;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.repository.TeamRegistrationRepository;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.aadi.event_registration.waitlist.service.WaitlistService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
public class RegistrationService {
    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    private static final List<RegistrationStatus> ACTIVE = List.of(RegistrationStatus.CONFIRMED, RegistrationStatus.WAITLISTED);
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final TeamRegistrationRepository teams;
    private final UserRepository users;
    private final TicketRepository tickets;
    private final WaitlistService waitlist;
    private final RefundPolicy refundPolicy;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final org.springframework.context.ApplicationEventPublisher domainEvents;

    public RegistrationService(EventRepository events, RegistrationRepository registrations,
            TeamRegistrationRepository teams, UserRepository users, TicketRepository tickets,
            WaitlistService waitlist, RefundPolicy refundPolicy, AppProperties properties,
            ObjectMapper objectMapper, Clock clock,
            org.springframework.context.ApplicationEventPublisher domainEvents) {
        this.events = events;
        this.registrations = registrations;
        this.teams = teams;
        this.users = users;
        this.tickets = tickets;
        this.waitlist = waitlist;
        this.refundPolicy = refundPolicy;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.domainEvents = domainEvents;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RegistrationResponse register(Long eventId, Long userId, Role role, RegisterForEventRequest request) {
        Event event = events.findByIdForUpdate(eventId).orElseThrow(() -> notFound("Event not found"));
        if (role != Role.ATTENDEE) throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Only attendees can register");
        Instant now = clock.instant();
        if (event.getStatus() != EventStatus.PUBLISHED || event.isSuppressed()) {
            throw conflict("EVENT_NOT_OPEN", "Event is not open for registration");
        }
        if (!now.isBefore(event.getEventDateTime())) throw conflict("EVENT_ALREADY_STARTED", "Event has already started");
        User lead = users.findById(userId).orElseThrow(() -> notFound("User not found"));
        if (registrations.existsByUserIdAndEventIdAndStatusIn(userId, eventId, ACTIVE)) {
            throw conflict("ALREADY_REGISTERED", "You already have an active registration for this event");
        }
        List<TeamMemberRequest> members = normalizeAndCheckMembers(request.members(), lead, eventId);
        int seatCount = 1 + members.size();
        if (!members.isEmpty() && (seatCount < properties.team().minSize() || seatCount > properties.team().maxSize())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Team size is outside the allowed range");
        }
        long confirmedSeats = registrations.sumSeatsByEventAndStatus(eventId, RegistrationStatus.CONFIRMED);
        Registration registration = new Registration();
        registration.setUser(lead);
        registration.setEvent(event);
        registration.setSeatCount(seatCount);
        registration.setRegisteredAt(now);
        boolean confirmed = confirmedSeats + seatCount <= event.getMaxCapacity();
        if (confirmed) {
            registration.setStatus(RegistrationStatus.CONFIRMED);
            registration.setConfirmedAt(now);
            registration.setAmountPaid(event.getTicketPrice().multiply(BigDecimal.valueOf(seatCount)).setScale(2, RoundingMode.HALF_UP));
        } else if (event.getWaitlistCap() > 0
                && registrations.countByEventIdAndStatus(eventId, RegistrationStatus.WAITLISTED) < event.getWaitlistCap()) {
            registration.setStatus(RegistrationStatus.WAITLISTED);
            registration.setAmountPaid(BigDecimal.ZERO.setScale(2));
        } else {
            throw conflict("EVENT_FULL", "Event has no available seats or waitlist capacity");
        }
        try {
            registration = registrations.saveAndFlush(registration);
        } catch (DataIntegrityViolationException duplicate) {
            throw conflict("ALREADY_REGISTERED", "You already have an active registration for this event");
        }
        if (!members.isEmpty()) saveTeam(registration, lead, event, members);
        List<Ticket> issued = confirmed ? tickets.saveAll(waitlist.makeTickets(registration, event, members)) : List.of();
        Integer position = registration.getStatus() == RegistrationStatus.WAITLISTED
                ? Math.toIntExact(registrations.countAhead(eventId, RegistrationStatus.WAITLISTED,
                    registration.getRegisteredAt(), registration.getId()) + 1) : null;
        domainEvents.publishEvent(new RegistrationDomainEvent(confirmed
                ? RegistrationDomainEvent.Type.REGISTRATION_CONFIRMED : RegistrationDomainEvent.Type.WAITLIST_JOINED,
                registration.getId()));
        log.info("Registration created id={} eventId={} status={}", registration.getId(), eventId, registration.getStatus());
        return RegistrationResponse.from(registration, issued, position);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, noRollbackFor = ApiException.class)
    public CancelRegistrationResponse cancel(Long registrationId, Long userId, Role role) {
        Registration initial = registrations.findById(registrationId).orElseThrow(() -> notFound("Registration not found"));
        Long eventId = initial.getEvent().getId();
        Event event = events.findByIdForUpdate(eventId).orElseThrow(() -> notFound("Registration not found"));
        Registration registration = registrations.findByIdForUpdate(registrationId)
                .orElseThrow(() -> notFound("Registration not found"));
        if (role != Role.ADMIN && !registration.getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Access is denied");
        }
        if (registration.getStatus() == RegistrationStatus.CANCELLED) return cancellationResponse(registration, List.of());
        Instant now = clock.instant();
        if (!now.isBefore(event.getEventDateTime())) throw conflict("EVENT_ALREADY_STARTED", "Event has already started");
        if (registration.getStatus() == RegistrationStatus.WAITLISTED) {
            registration.setStatus(RegistrationStatus.CANCELLED);
            registration.setCancelReason(CancelReason.ATTENDEE_CANCELLED);
            registration.setCancelledAt(now);
            registration.setRefundAmount(BigDecimal.ZERO.setScale(2));
            registration.setRefundStatus(RefundStatus.NONE);
            registrations.save(registration);
            log.info("Registration cancelled id={} status=CANCELLED", registrationId);
            return cancellationResponse(registration, List.of());
        }
        List<Ticket> heldTickets = tickets.findByRegistrationIdForUpdate(registrationId);
        if (heldTickets.size() != registration.getSeatCount()
                || heldTickets.stream().anyMatch(ticket -> ticket.getStatus() == TicketStatus.USED)) {
            throw conflict("TICKET_ALREADY_USED", "A ticket has already been checked in");
        }
        heldTickets.forEach(ticket -> ticket.setStatus(TicketStatus.CANCELLED));
        tickets.saveAll(heldTickets);
        BigDecimal refund = refundPolicy.refund(registration.getAmountPaid(), event.getEventDateTime());
        registration.setStatus(RegistrationStatus.CANCELLED);
        registration.setCancelReason(CancelReason.ATTENDEE_CANCELLED);
        registration.setCancelledAt(now);
        registration.setRefundAmount(refund);
        registration.setRefundStatus(refund.signum() > 0 ? RefundStatus.PENDING : RefundStatus.NONE);
        registrations.save(registration);
        List<Long> promoted = waitlist.promoteWhilePossible(event);
        log.info("Registration cancelled id={} status=CANCELLED", registrationId);
        return cancellationResponse(registration, promoted);
    }

    @Transactional(readOnly = true)
    public RegistrationResponse get(Long id, Long userId, Role role) {
        Registration registration = registrations.findById(id).orElseThrow(() -> notFound("Registration not found"));
        boolean permitted = role == Role.ADMIN || registration.getUser().getId().equals(userId)
                || (role == Role.ORGANISER && registration.getEvent().getOrganiser().getId().equals(userId));
        if (!permitted) throw notFound("Registration not found");
        return RegistrationResponse.from(registration, tickets.findByRegistrationId(id), waitlistPosition(registration));
    }

    @Transactional(readOnly = true)
    public PageResponse<RegistrationResponse> mine(Long userId, int page, int size) {
        Page<Registration> result = registrations.findByUserIdOrderByRegisteredAtDesc(userId, pageRequest(page, size));
        return PageResponse.from(result, r -> RegistrationResponse.from(r, tickets.findByRegistrationId(r.getId()), waitlistPosition(r)));
    }

    @Transactional(readOnly = true)
    public PageResponse<RegistrationResponse> attendees(Long eventId, Long userId, Role role,
                                                          RegistrationStatus status, int page, int size) {
        Event event = events.findById(eventId).orElseThrow(() -> notFound("Event not found"));
        if (role != Role.ADMIN && !(role == Role.ORGANISER && event.getOrganiser().getId().equals(userId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_EVENT_OWNER", "You do not own this event");
        }
        Page<Registration> result = status == null
                ? registrations.findByEventId(eventId, pageRequest(page, size))
                : registrations.findByEventIdAndStatus(eventId, status, pageRequest(page, size));
        return PageResponse.from(result, r -> RegistrationResponse.from(r, tickets.findByRegistrationId(r.getId()), waitlistPosition(r)));
    }

    private List<TeamMemberRequest> normalizeAndCheckMembers(List<TeamMemberRequest> raw, User lead, Long eventId) {
        List<TeamMemberRequest> members = raw == null ? List.of() : raw;
        if (members.isEmpty()) return List.of();
        Set<String> emails = new HashSet<>();
        emails.add(lead.getEmail().toLowerCase(Locale.ROOT));
        List<TeamMemberRequest> normalized = new ArrayList<>();
        for (TeamMemberRequest member : members) {
            String email = member.email().trim().toLowerCase(Locale.ROOT);
            if (!emails.add(email)) throw conflict("DUPLICATE_MEMBER", "Team member emails must be unique");
            if (users.findByEmail(email).filter(existing -> registrations.existsByUserIdAndEventIdAndStatusIn(
                    existing.getId(), eventId, ACTIVE)).isPresent()) {
                throw conflict("DUPLICATE_MEMBER", "A team member already has an active registration");
            }
            normalized.add(new TeamMemberRequest(member.name().trim(), email));
        }
        if (tickets.countActiveTicketEmails(eventId, ACTIVE, new ArrayList<>(emails)) > 0) {
            throw conflict("DUPLICATE_MEMBER", "A team member already holds a ticket for this event");
        }
        return List.copyOf(normalized);
    }

    private void saveTeam(Registration registration, User lead, Event event, List<TeamMemberRequest> members) {
        TeamRegistration team = new TeamRegistration();
        team.setRegistration(registration);
        team.setLeadUser(lead);
        team.setEvent(event);
        team.setMemberCount(registration.getSeatCount());
        team.setGroupToken(UUID.randomUUID().toString());
        try {
            team.setMembersJson(objectMapper.writeValueAsString(members));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not store team member details", e);
        }
        teams.save(team);
    }

    private Integer waitlistPosition(Registration registration) {
        return registration.getStatus() == RegistrationStatus.WAITLISTED
                ? Math.toIntExact(registrations.countAhead(registration.getEvent().getId(), RegistrationStatus.WAITLISTED,
                    registration.getRegisteredAt(), registration.getId()) + 1) : null;
    }

    private static CancelRegistrationResponse cancellationResponse(Registration registration, List<Long> promoted) {
        return new CancelRegistrationResponse(registration.getId(), registration.getStatus().name(),
                registration.getRefundAmount(), registration.getRefundStatus(), promoted);
    }

    private static PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
    }

    private static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
