package com.msp.test.clockdriver;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe controllable {@link Clock} implementation for deterministic time-travel testing.
 * <p>
 * Supports atomic {@link #advanceBy(Duration)}, {@link #rewindBy(Duration)}, {@link #setInstant(Instant)},
 * {@link #tick(Duration)}, and {@link #reset()} operations. Views created via {@link #withZone(ZoneId)}
 * share the same underlying atomic instant reference so advancing time updates all zoned views consistently.
 */
public final class TimeTravelClock extends Clock {

    private final AtomicReference<Instant> currentInstant;
    private final Instant initialInstant;
    private final ZoneId zone;

    private TimeTravelClock(AtomicReference<Instant> currentInstant, Instant initialInstant, ZoneId zone) {
        this.currentInstant = Objects.requireNonNull(currentInstant, "currentInstant must not be null");
        this.initialInstant = Objects.requireNonNull(initialInstant, "initialInstant must not be null");
        this.zone = Objects.requireNonNull(zone, "zone must not be null");
    }

    /**
     * Creates a new {@code TimeTravelClock} fixed at the given {@link Instant} in UTC.
     */
    public static TimeTravelClock fixedAt(Instant instant) {
        return fixedAt(instant, ZoneOffset.UTC);
    }

    /**
     * Creates a new {@code TimeTravelClock} fixed at the given {@link Instant} and {@link ZoneId}.
     */
    public static TimeTravelClock fixedAt(Instant instant, ZoneId zone) {
        Objects.requireNonNull(instant, "instant must not be null");
        Objects.requireNonNull(zone, "zone must not be null");
        return new TimeTravelClock(new AtomicReference<>(instant), instant, zone);
    }

    /**
     * Creates a new {@code TimeTravelClock} fixed at the given epoch milliseconds in UTC.
     */
    public static TimeTravelClock fromEpochMilli(long epochMilli) {
        return fixedAt(Instant.ofEpochMilli(epochMilli), ZoneOffset.UTC);
    }

    /**
     * Creates a new {@code TimeTravelClock} initialized to the current system UTC instant.
     */
    public static TimeTravelClock systemUtcCopy() {
        return fixedAt(Instant.now(), ZoneOffset.UTC);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public TimeTravelClock withZone(ZoneId zone) {
        Objects.requireNonNull(zone, "zone must not be null");
        if (this.zone.equals(zone)) {
            return this;
        }
        return new TimeTravelClock(this.currentInstant, this.initialInstant, zone);
    }

    @Override
    public Instant instant() {
        return currentInstant.get();
    }

    /**
     * Atomically advances the clock forward by the given non-negative duration.
     *
     * @param duration non-negative duration to advance
     * @return the updated {@link Instant}
     */
    public Instant advanceBy(Duration duration) {
        validateNonNegative(duration, "duration");
        return currentInstant.updateAndGet(now -> now.plus(duration));
    }

    /**
     * Atomically rewinds the clock backward by the given non-negative duration.
     *
     * @param duration non-negative duration to rewind
     * @return the updated {@link Instant}
     */
    public Instant rewindBy(Duration duration) {
        validateNonNegative(duration, "duration");
        return currentInstant.updateAndGet(now -> now.minus(duration));
    }

    /**
     * Atomically sets the clock to the specified instant.
     *
     * @param instant target instant (must not be null)
     * @return the newly set {@link Instant}
     */
    public Instant setInstant(Instant instant) {
        Objects.requireNonNull(instant, "instant must not be null");
        currentInstant.set(instant);
        return instant;
    }

    /**
     * Advances the clock by one discrete tick step (non-negative duration).
     *
     * @param step non-negative tick duration
     * @return the updated {@link Instant}
     */
    public Instant tick(Duration step) {
        validateNonNegative(step, "step");
        return currentInstant.updateAndGet(now -> now.plus(step));
    }

    /**
     * Convenience method to advance the clock by the given number of seconds.
     */
    public Instant tickSeconds(long seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException("seconds must be non-negative: " + seconds);
        }
        return tick(Duration.ofSeconds(seconds));
    }

    /**
     * Convenience method to advance the clock by the given number of milliseconds.
     */
    public Instant tickMillis(long millis) {
        if (millis < 0) {
            throw new IllegalArgumentException("millis must be non-negative: " + millis);
        }
        return tick(Duration.ofMillis(millis));
    }

    /**
     * Atomically resets the clock back to its initial instant.
     *
     * @return the initial {@link Instant}
     */
    public Instant reset() {
        currentInstant.set(initialInstant);
        return initialInstant;
    }

    /**
     * Returns the initial instant this clock was created with.
     */
    public Instant initialInstant() {
        return initialInstant;
    }

    /**
     * Returns the signed elapsed duration between the initial instant and the current instant.
     */
    public Duration elapsedSinceStart() {
        return Duration.between(initialInstant, currentInstant.get());
    }

    /**
     * Returns {@code true} if the current clock instant is equal to or after {@code deadline}.
     */
    public boolean hasReached(Instant deadline) {
        Objects.requireNonNull(deadline, "deadline must not be null");
        return !currentInstant.get().isBefore(deadline);
    }

    /**
     * Creates an independent copy of this clock at the current instant and zone.
     */
    public TimeTravelClock fork() {
        return fixedAt(currentInstant.get(), zone);
    }

    private static void validateNonNegative(Duration duration, String name) {
        Objects.requireNonNull(duration, name + " must not be null");
        if (duration.isNegative()) {
            throw new IllegalArgumentException(name + " must not be negative: " + duration);
        }
    }

    @Override
    public String toString() {
        return "TimeTravelClock[" + currentInstant.get() + ", " + zone + "]";
    }
}
