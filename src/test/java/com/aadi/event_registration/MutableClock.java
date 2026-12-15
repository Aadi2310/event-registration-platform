package com.aadi.event_registration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class MutableClock extends Clock {
    private final AtomicReference<Instant> instant;

    public MutableClock(Instant initialInstant) {
        instant = new AtomicReference<>(Objects.requireNonNull(initialInstant));
    }

    public void setInstant(Instant value) {
        instant.set(Objects.requireNonNull(value));
    }

    public void advance(Duration duration) {
        instant.updateAndGet(current -> current.plus(duration));
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        if (!ZoneOffset.UTC.equals(zone)) throw new UnsupportedOperationException("Test clock is fixed to UTC");
        return this;
    }

    @Override
    public Instant instant() {
        return instant.get();
    }
}
