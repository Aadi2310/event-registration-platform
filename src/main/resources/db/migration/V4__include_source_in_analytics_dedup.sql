ALTER TABLE event_analytics_dedup
    DROP INDEX uq_event_analytics_dedup,
    ADD UNIQUE KEY uq_event_analytics_dedup (event_id, visitor_hash, action, event_day, source);
