package com.aadi.event_registration.waitlist.service;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.config.AppProperties;
import com.aadi.event_registration.event.entity.Event;
import com.aadi.event_registration.registration.entity.Registration;
import com.aadi.event_registration.registration.entity.RegistrationStatus;
import com.aadi.event_registration.registration.repository.RegistrationRepository;
import com.aadi.event_registration.registration.repository.TeamRegistrationRepository;
import com.aadi.event_registration.registration.dto.TeamMemberRequest;
import com.aadi.event_registration.registration.service.RegistrationDomainEvent;
import com.aadi.event_registration.ticketing.entity.Ticket;
import com.aadi.event_registration.ticketing.entity.TicketStatus;
import com.aadi.event_registration.ticketing.repository.TicketRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class WaitlistService {
    private final RegistrationRepository registrations;
    private final TeamRegistrationRepository teams;
    private final TicketRepository tickets;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public WaitlistService(RegistrationRepository registrations, TeamRegistrationRepository teams,
                           TicketRepository tickets, ObjectMapper objectMapper, Clock clock,
                           ApplicationEventPublisher events) {
        this.registrations = registrations;
        this.teams = teams;
        this.tickets = tickets;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.events = events;
    }

    public List<Long> promoteWhilePossible(Event event) {
        List<Long> promoted = new ArrayList<>();
        while (true) {
            long confirmedSeats = registrations.sumSeatsByEventAndStatus(event.getId(), RegistrationStatus.CONFIRMED);
            int freeSeats = event.getMaxCapacity() - Math.toIntExact(confirmedSeats);
            if (freeSeats <= 0) break;
            List<Registration> candidates = registrations.findPromotable(event.getId(),
                    RegistrationStatus.WAITLISTED, freeSeats, PageRequest.of(0, 100));
            if (candidates.isEmpty()) break;
            Registration candidate = candidates.getFirst();
            candidate.setStatus(RegistrationStatus.CONFIRMED);
            candidate.setConfirmedAt(clock.instant());
            candidate.setAmountPaid(event.getTicketPrice().multiply(java.math.BigDecimal.valueOf(candidate.getSeatCount()))
                    .setScale(2, RoundingMode.HALF_UP));
            registrations.save(candidate);
            List<Ticket> issued = makeTickets(candidate, event, holders(candidate));
            tickets.saveAll(issued);
            promoted.add(candidate.getId());
            events.publishEvent(new RegistrationDomainEvent(RegistrationDomainEvent.Type.WAITLIST_PROMOTED,
                    candidate.getId()));
        }
        return promoted;
    }

    private List<TeamMemberRequest> holders(Registration registration) {
        return teams.findByRegistrationId(registration.getId()).map(team -> {
            try {
                return objectMapper.readValue(team.getMembersJson(), new TypeReference<List<TeamMemberRequest>>() {});
            } catch (IOException exception) {
                throw new IllegalStateException("Stored team member data is invalid", exception);
            }
        }).orElse(List.of());
    }

    public List<Ticket> makeTickets(Registration registration, Event event, List<TeamMemberRequest> members) {
        List<Ticket> issued = new ArrayList<>();
        User lead = registration.getUser();
        issued.add(ticket(registration, lead.getName(), lead.getEmail()));
        for (TeamMemberRequest member : members) {
            issued.add(ticket(registration, member.name(), member.email()));
        }
        return issued;
    }

    private Ticket ticket(Registration registration, String name, String email) {
        Ticket ticket = new Ticket();
        ticket.setRegistration(registration);
        ticket.setToken(UUID.randomUUID().toString());
        ticket.setHolderName(name);
        ticket.setHolderEmail(email);
        ticket.setStatus(TicketStatus.CONFIRMED);
        ticket.setIssuedAt(clock.instant());
        return ticket;
    }
}
