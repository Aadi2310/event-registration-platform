package com.aadi.event_registration.ticketing.entity;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.registration.entity.Registration;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "tickets", indexes = @Index(name = "ix_ticket_reg", columnList = "registration_id"),
        uniqueConstraints = @UniqueConstraint(name = "uq_ticket_token", columnNames = "token"))
@Getter
@Setter
@NoArgsConstructor
public class Ticket {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", nullable = false)
    private Registration registration;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, unique = true, length = 36)
    private String token;
    @Column(name = "holder_name", nullable = false, length = 100)
    private String holderName;
    @Column(name = "holder_email", nullable = false, length = 254)
    private String holderEmail;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketStatus status = TicketStatus.CONFIRMED;
    @Column(name = "issued_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant issuedAt;
    @Column(name = "used_at", columnDefinition = "DATETIME(3)")
    private Instant usedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_in_by")
    private User checkedInBy;
}
