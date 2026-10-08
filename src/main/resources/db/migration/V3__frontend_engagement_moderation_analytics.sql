ALTER TABLE events
    MODIFY COLUMN status ENUM('DRAFT','PENDING_REVIEW','REJECTED','PUBLISHED','ONGOING','COMPLETED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN moderation_submitted_at DATETIME(3) NULL,
    ADD COLUMN moderation_reviewed_at DATETIME(3) NULL,
    ADD COLUMN moderation_reviewer_id BIGINT NULL,
    ADD COLUMN moderation_reason VARCHAR(500) NULL,
    ADD COLUMN category VARCHAR(60) NOT NULL DEFAULT 'Other',
    ADD COLUMN cover_image_url VARCHAR(2000) NULL,
    ADD COLUMN is_flagged BOOLEAN NOT NULL DEFAULT 0,
    ADD COLUMN flag_reason VARCHAR(500) NULL,
    ADD COLUMN flagged_at DATETIME(3) NULL,
    ADD COLUMN flagged_by BIGINT NULL,
    ADD KEY ix_events_moderation (status, moderation_submitted_at),
    ADD CONSTRAINT fk_event_moderation_reviewer FOREIGN KEY (moderation_reviewer_id) REFERENCES users(id),
    ADD CONSTRAINT fk_event_flagger FOREIGN KEY (flagged_by) REFERENCES users(id);

ALTER TABLE users
    ADD COLUMN banned_at DATETIME(3) NULL,
    ADD COLUMN banned_until DATETIME(3) NULL,
    ADD COLUMN ban_reason VARCHAR(500) NULL,
    ADD COLUMN banned_by BIGINT NULL,
    ADD CONSTRAINT fk_user_banned_by FOREIGN KEY (banned_by) REFERENCES users(id);

CREATE TABLE event_reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    rating INT NOT NULL,
    comment_text VARCHAR(2000) NULL,
    status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
    moderation_reason VARCHAR(500) NULL,
    moderated_by BIGINT NULL,
    moderated_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    UNIQUE KEY uq_event_review_user (event_id, user_id),
    KEY ix_review_queue (status, created_at),
    CONSTRAINT fk_review_event FOREIGN KEY (event_id) REFERENCES events(id),
    CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_review_moderator FOREIGN KEY (moderated_by) REFERENCES users(id),
    CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE event_analytics_dedup (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    visitor_hash CHAR(64) NOT NULL,
    action ENUM('VIEW','REGISTRATION_START') NOT NULL,
    event_day DATE NOT NULL,
    source VARCHAR(20) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    UNIQUE KEY uq_event_analytics_dedup (event_id, visitor_hash, action, event_day),
    KEY ix_event_analytics_dedup_created (created_at),
    CONSTRAINT fk_analytics_dedup_event FOREIGN KEY (event_id) REFERENCES events(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE event_analytics_daily (
    event_id BIGINT NOT NULL,
    event_day DATE NOT NULL,
    source VARCHAR(20) NOT NULL,
    views BIGINT NOT NULL DEFAULT 0,
    registration_starts BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (event_id, event_day, source),
    CONSTRAINT fk_analytics_daily_event FOREIGN KEY (event_id) REFERENCES events(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id VARCHAR(100) NULL,
    details JSON NULL,
    trace_id VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL,
    KEY ix_audit_created (created_at),
    KEY ix_audit_actor (actor_id, created_at),
    KEY ix_audit_entity (entity_type, entity_id, created_at),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
