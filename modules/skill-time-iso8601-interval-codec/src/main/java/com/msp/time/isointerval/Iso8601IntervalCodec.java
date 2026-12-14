package com.msp.time.isointerval;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Parses and formats ISO-8601 time intervals in all three standard forms:
 * {@code start/end}, {@code start/duration}, and {@code duration/end}.
 */
public final class Iso8601IntervalCodec {

    public record TimeInterval(Instant start, Instant end) {
        public TimeInterval {
            Objects.requireNonNull(start, "start");
            Objects.requireNonNull(end, "end");
            if (end.isBefore(start)) {
                throw new IllegalArgumentException("Interval end must not be before start");
            }
        }

        public Duration duration() { return Duration.between(start, end); }
        public boolean contains(Instant instant) { return !instant.isBefore(start) && instant.isBefore(end); }
        public boolean overlaps(TimeInterval other) { return start.isBefore(other.end) && other.start.isBefore(end); }
        public String toIsoStartEnd() { return start + "/" + end; }
        public String toIsoStartDuration() { return start + "/" + duration(); }
    }

    private Iso8601IntervalCodec() {}

    public static TimeInterval parse(String isoInterval) {
        Objects.requireNonNull(isoInterval, "isoInterval");
        String[] parts = isoInterval.trim().split("/", -1);
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            throw new IllegalArgumentException("ISO-8601 interval must have two '/' separated parts: " + isoInterval);
        }
        boolean leftDur = parts[0].startsWith("P") || parts[0].startsWith("-P");
        boolean rightDur = parts[1].startsWith("P") || parts[1].startsWith("-P");
        if (leftDur && rightDur) {
            throw new IllegalArgumentException("Both sides cannot be durations: " + isoInterval);
        }
        if (leftDur) {
            Duration d = Duration.parse(parts[0]);
            Instant end = Instant.parse(parts[1]);
            return new TimeInterval(end.minus(d), end);
        }
        if (rightDur) {
            Instant start = Instant.parse(parts[0]);
            Duration d = Duration.parse(parts[1]);
            return new TimeInterval(start, start.plus(d));
        }
        return new TimeInterval(Instant.parse(parts[0]), Instant.parse(parts[1]));
    }
}
