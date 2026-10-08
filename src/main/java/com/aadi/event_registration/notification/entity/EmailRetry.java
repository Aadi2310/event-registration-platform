package com.aadi.event_registration.notification.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "email_retry_queue", indexes = @Index(name = "ix_retry_due", columnList = "status, next_retry_at"))
@Getter
@Setter
@NoArgsConstructor
public class EmailRetry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 254)
    private String recipient;
    @Column(nullable = false, length = 300)
    private String subject;
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String body;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "next_retry_at", nullable = false, columnDefinition = "DATETIME(3)")
    private Instant nextRetryAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmailRetryStatus status = EmailRetryStatus.PENDING;
    @Column(name = "last_error", length = 500)
    private String lastError;
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(3)")
    private Instant createdAt;
}
