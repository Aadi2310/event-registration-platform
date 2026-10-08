CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role ENUM('ADMIN','ORGANISER','ATTENDEE') NOT NULL,
    is_verified BOOLEAN NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL,
    UNIQUE KEY uq_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    family_id CHAR(36) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    UNIQUE KEY uq_rt_hash (token_hash),
    KEY ix_rt_family (family_id),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    organiser_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NULL,
    venue VARCHAR(300) NOT NULL,
    event_date DATETIME(3) NOT NULL,
    end_date DATETIME(3) NOT NULL,
    max_capacity INT NOT NULL,
    waitlist_cap INT NOT NULL DEFAULT 50,
    price DECIMAL(10,2) NOT NULL,
    status ENUM('DRAFT','PUBLISHED','ONGOING','COMPLETED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
    is_featured BOOLEAN NOT NULL DEFAULT 0,
    is_suppressed BOOLEAN NOT NULL DEFAULT 0,
    refund_eligible BOOLEAN NOT NULL DEFAULT 0,
    cancellation_reason VARCHAR(500) NULL,
    cancellation_processed_at DATETIME(3) NULL,
    deleted_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    KEY ix_events_status_date (status, event_date),
    KEY ix_events_org (organiser_id),
    CONSTRAINT fk_events_organiser FOREIGN KEY (organiser_id) REFERENCES users(id),
    CONSTRAINT ck_events_capacity CHECK (max_capacity > 0),
    CONSTRAINT ck_events_price CHECK (price >= 0),
    CONSTRAINT ck_events_dates CHECK (end_date > event_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE registrations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    seat_count INT NOT NULL DEFAULT 1,
    status ENUM('CONFIRMED','WAITLISTED','CANCELLED') NOT NULL,
    amount_paid DECIMAL(10,2) NOT NULL DEFAULT 0,
    refund_amount DECIMAL(10,2) NOT NULL DEFAULT 0,
    refund_status ENUM('NONE','PENDING') NOT NULL DEFAULT 'NONE',
    cancel_reason ENUM('ATTENDEE_CANCELLED','EVENT_CANCELLED','WAITLIST_EXPIRED') NULL,
    registered_at DATETIME(3) NOT NULL,
    confirmed_at DATETIME(3) NULL,
    cancelled_at DATETIME(3) NULL,
    reminder_sent_at DATETIME(3) NULL,
    active_flag TINYINT GENERATED ALWAYS AS (CASE WHEN status IN ('CONFIRMED','WAITLISTED') THEN 1 ELSE NULL END) STORED,
    UNIQUE KEY uq_one_active (user_id, event_id, active_flag),
    KEY ix_reg_event_status (event_id, status, registered_at, id),
    CONSTRAINT fk_registrations_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_registrations_event FOREIGN KEY (event_id) REFERENCES events(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE team_registrations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration_id BIGINT NOT NULL UNIQUE,
    lead_user_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    member_count INT NOT NULL,
    group_token CHAR(36) NOT NULL UNIQUE,
    CONSTRAINT fk_team_registration FOREIGN KEY (registration_id) REFERENCES registrations(id),
    CONSTRAINT fk_team_lead FOREIGN KEY (lead_user_id) REFERENCES users(id),
    CONSTRAINT fk_team_event FOREIGN KEY (event_id) REFERENCES events(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tickets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration_id BIGINT NOT NULL,
    token CHAR(36) NOT NULL,
    holder_name VARCHAR(100) NOT NULL,
    holder_email VARCHAR(254) NOT NULL,
    status ENUM('CONFIRMED','USED','CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
    issued_at DATETIME(3) NOT NULL,
    used_at DATETIME(3) NULL,
    checked_in_by BIGINT NULL,
    UNIQUE KEY uq_ticket_token (token),
    KEY ix_ticket_reg (registration_id),
    CONSTRAINT fk_tickets_registration FOREIGN KEY (registration_id) REFERENCES registrations(id),
    CONSTRAINT fk_tickets_checkin_user FOREIGN KEY (checked_in_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE email_retry_queue (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient VARCHAR(254) NOT NULL,
    subject VARCHAR(300) NOT NULL,
    body MEDIUMTEXT NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    next_retry_at DATETIME(3) NOT NULL,
    status ENUM('PENDING','SENT','FAILED') NOT NULL DEFAULT 'PENDING',
    last_error VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    KEY ix_retry_due (status, next_retry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
