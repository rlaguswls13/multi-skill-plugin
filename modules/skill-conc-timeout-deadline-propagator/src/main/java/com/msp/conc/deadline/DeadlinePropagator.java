package com.msp.conc.deadline;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Propagates absolute call-chain deadlines via {@link ThreadLocal}, supporting nested tightening
 * (child deadline can never extend parent deadline) and wire header serialization ({@code X-Deadline-Epoch-Ms}).
 */
public final class DeadlinePropagator {

    public static final class DeadlineExceededException extends RuntimeException {
        public DeadlineExceededException(String message) {
            super(message);
        }
    }

    private static final ThreadLocal<Instant> CURRENT = new ThreadLocal<>();

    private DeadlinePropagator() {}

    public static Optional<Instant> currentDeadline() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static Duration remaining(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        Instant d = CURRENT.get();
        if (d == null) return Duration.ofSeconds(Long.MAX_VALUE);
        Duration rem = Duration.between(Instant.now(clock), d);
        return rem.isNegative() ? Duration.ZERO : rem;
    }

    public static void checkNotExpired(Clock clock) {
        Instant d = CURRENT.get();
        if (d != null && !Instant.now(clock).isBefore(d)) {
            throw new DeadlineExceededException("Call deadline exceeded at " + d);
        }
    }

    public static <T> T runWithTimeout(Duration timeout, Clock clock, Supplier<T> action) {
        Objects.requireNonNull(timeout, "timeout");
        Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(action, "action");
        Instant requested = Instant.now(clock).plus(timeout);
        return runWithDeadline(requested, action);
    }

    public static <T> T runWithDeadline(Instant deadline, Supplier<T> action) {
        Objects.requireNonNull(deadline, "deadline");
        Objects.requireNonNull(action, "action");
        Instant previous = CURRENT.get();
        Instant effective = (previous != null && previous.isBefore(deadline)) ? previous : deadline;
        CURRENT.set(effective);
        try {
            return action.get();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static String toHeaderValue(Instant deadline) {
        return Long.toString(Objects.requireNonNull(deadline, "deadline").toEpochMilli());
    }

    public static Instant fromHeaderValue(String headerValue) {
        return Instant.ofEpochMilli(Long.parseLong(Objects.requireNonNull(headerValue, "headerValue").trim()));
    }
}
