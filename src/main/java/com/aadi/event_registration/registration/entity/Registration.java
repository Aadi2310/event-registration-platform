package com.aadi.event_registration.registration.entity;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.event.entity.Event;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "registrations", indexes = @Index(name = "ix_reg_event_status", columnList = "event_id, status, registered_at, id"))
@Getter
@Setter
@NoArgsConstructor
public class Registration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;
    @Column(name = "seat_count", nullable = false)
    private int seatCount = 1;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RegistrationStatus status;
    @Column(name = "amount_paid", nullable = false, precision = 10, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO.setScale(2);
    @Column(name = "refund_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal refundAmount = BigDecimal.ZERO.setScale(2);
    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", nullable = false, length = 20)
    private RefundStatus refundStatus = RefundStatus.NONE;
    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_reason", length = 30)
    private CancelReason cancelReason;
    @Column(name = "registered_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant registeredAt;
    @Column(name = "confirmed_at", columnDefinition = "DATETIME(3)")
    private Instant confirmedAt;
    @Column(name = "cancelled_at", columnDefinition = "DATETIME(3)")
    private Instant cancelledAt;
    @Column(name = "reminder_sent_at", columnDefinition = "DATETIME(3)")
    private Instant reminderSentAt;
}
