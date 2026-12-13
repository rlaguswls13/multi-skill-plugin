package com.msp.time.intervaltree;

import java.time.Instant;
import java.util.Objects;

/**
 * Half-open time interval {@code [start, end)} with an optional generic payload.
 * Point intervals ({@code start == end}) are also supported.
 */
public record TimeInterval<T>(long start, long end, T payload) {

    public TimeInterval {
        if (end < start) {
            throw new IllegalArgumentException("Interval end (" + end + ") must be >= start (" + start + ")");
        }
    }

    public static <T> TimeInterval<T> of(long start, long end, T payload) {
        return new TimeInterval<>(start, end, payload);
    }

    public static <T> TimeInterval<T> of(Instant start, Instant end, T payload) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        return new TimeInterval<>(start.toEpochMilli(), end.toEpochMilli(), payload);
    }

    public long length() {
        return end - start;
    }

    public boolean isPoint() {
        return start == end;
    }

    /**
     * Half-open overlap check for {@code [start, end)} against {@code [qStart, qEnd)}.
     */
    public boolean overlaps(long qStart, long qEnd) {
        if (qEnd < qStart) {
            throw new IllegalArgumentException("Query end must be >= query start");
        }
        if (start == end && qStart == qEnd) {
            return start == qStart;
        }
        if (start == end) {
            return qStart <= start && start < qEnd;
        }
        if (qStart == qEnd) {
            return start <= qStart && qStart < end;
        }
        return start < qEnd && qStart < end;
    }

    public boolean containsPoint(long point) {
        if (start == end) {
            return start == point;
        }
        return start <= point && point < end;
    }
}
