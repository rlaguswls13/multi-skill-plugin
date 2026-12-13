package com.msp.time.freebusy;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Half-open instant interval {@code [start, end)} representing a busy or free time slot.
 */
public record TimeSlot(Instant start, Instant end) {

    public TimeSlot {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("end (" + end + ") must not be before start (" + start + ")");
        }
    }

    public static TimeSlot of(Instant start, Instant end) {
        return new TimeSlot(start, end);
    }

    public static TimeSlot of(Instant start, Duration duration) {
        Objects.requireNonNull(duration, "duration must not be null");
        if (duration.isNegative()) {
            throw new IllegalArgumentException("duration must not be negative");
        }
        return new TimeSlot(start, start.plus(duration));
    }

    public Duration duration() {
        return Duration.between(start, end);
    }

    public boolean isEmpty() {
        return start.equals(end);
    }
}
