package com.msp.ds.rangeset;

import java.util.Objects;

/**
 * Immutable interval over a {@link Comparable} domain supporting closed and open endpoints.
 *
 * @param <T> comparable value type
 */
public record Range<T extends Comparable<T>>(
        T start,
        T end,
        boolean startInclusive,
        boolean endInclusive
) implements Comparable<Range<T>> {

    public Range {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        int cmp = start.compareTo(end);
        if (cmp > 0) {
            throw new IllegalArgumentException("start (" + start + ") must be <= end (" + end + ")");
        }
        if (cmp == 0 && !(startInclusive && endInclusive)) {
            throw new IllegalArgumentException("Empty degenerate range is not allowed: " + format(start, end, startInclusive, endInclusive));
        }
    }

    /**
     * Creates a closed interval {@code [start, end]}.
     */
    public static <T extends Comparable<T>> Range<T> closed(T start, T end) {
        return new Range<>(start, end, true, true);
    }

    /**
     * Creates an open interval {@code (start, end)}.
     */
    public static <T extends Comparable<T>> Range<T> open(T start, T end) {
        return new Range<>(start, end, false, false);
    }

    /**
     * Creates a half-open interval {@code [start, end)}.
     */
    public static <T extends Comparable<T>> Range<T> closedOpen(T start, T end) {
        return new Range<>(start, end, true, false);
    }

    /**
     * Creates a half-open interval {@code (start, end]}.
     */
    public static <T extends Comparable<T>> Range<T> openClosed(T start, T end) {
        return new Range<>(start, end, false, true);
    }

    /**
     * Returns {@code true} if {@code value} lies within this interval.
     */
    public boolean contains(T value) {
        Objects.requireNonNull(value, "value must not be null");
        int cmpStart = value.compareTo(start);
        if (cmpStart < 0 || (cmpStart == 0 && !startInclusive)) {
            return false;
        }
        int cmpEnd = value.compareTo(end);
        return cmpEnd < 0 || (cmpEnd == 0 && endInclusive);
    }

    /**
     * Returns {@code true} if every point in {@code other} is also contained in this interval.
     */
    public boolean encloses(Range<T> other) {
        Objects.requireNonNull(other, "other must not be null");
        int cmpStart = this.start.compareTo(other.start);
        if (cmpStart > 0 || (cmpStart == 0 && !this.startInclusive && other.startInclusive)) {
            return false;
        }
        int cmpEnd = this.end.compareTo(other.end);
        return cmpEnd > 0 || (cmpEnd == 0 && (this.endInclusive || !other.endInclusive));
    }

    /**
     * Returns {@code true} if this interval and {@code other} share at least one common point.
     */
    public boolean overlaps(Range<T> other) {
        Objects.requireNonNull(other, "other must not be null");
        return !isStrictlyBefore(this, other) && !isStrictlyBefore(other, this);
    }

    /**
     * Returns {@code true} if this interval and {@code other} overlap or touch without any gap.
     */
    public boolean isConnected(Range<T> other) {
        Objects.requireNonNull(other, "other must not be null");
        return !hasGapBefore(this, other) && !hasGapBefore(other, this);
    }

    /**
     * Returns the minimal bounding interval covering both {@code this} and {@code other}.
     */
    public Range<T> span(Range<T> other) {
        Objects.requireNonNull(other, "other must not be null");
        int cmpStart = this.start.compareTo(other.start);
        T newStart;
        boolean newStartInc;
        if (cmpStart < 0) {
            newStart = this.start;
            newStartInc = this.startInclusive;
        } else if (cmpStart > 0) {
            newStart = other.start;
            newStartInc = other.startInclusive;
        } else {
            newStart = this.start;
            newStartInc = this.startInclusive || other.startInclusive;
        }

        int cmpEnd = this.end.compareTo(other.end);
        T newEnd;
        boolean newEndInc;
        if (cmpEnd > 0) {
            newEnd = this.end;
            newEndInc = this.endInclusive;
        } else if (cmpEnd < 0) {
            newEnd = other.end;
            newEndInc = other.endInclusive;
        } else {
            newEnd = this.end;
            newEndInc = this.endInclusive || other.endInclusive;
        }
        return new Range<>(newStart, newEnd, newStartInc, newEndInc);
    }

    @Override
    public int compareTo(Range<T> other) {
        int cmp = this.start.compareTo(other.start);
        if (cmp != 0) {
            return cmp;
        }
        if (this.startInclusive != other.startInclusive) {
            return this.startInclusive ? -1 : 1;
        }
        cmp = this.end.compareTo(other.end);
        if (cmp != 0) {
            return cmp;
        }
        if (this.endInclusive != other.endInclusive) {
            return this.endInclusive ? 1 : -1;
        }
        return 0;
    }

    @Override
    public String toString() {
        return format(start, end, startInclusive, endInclusive);
    }

    private static <T> String format(T start, T end, boolean startInc, boolean endInc) {
        return (startInc ? "[" : "(") + start + ", " + end + (endInc ? "]" : ")");
    }

    private static <T extends Comparable<T>> boolean isStrictlyBefore(Range<T> a, Range<T> b) {
        int cmp = a.end.compareTo(b.start);
        return cmp < 0 || (cmp == 0 && !(a.endInclusive && b.startInclusive));
    }

    private static <T extends Comparable<T>> boolean hasGapBefore(Range<T> a, Range<T> b) {
        int cmp = a.end.compareTo(b.start);
        return cmp < 0 || (cmp == 0 && !a.endInclusive && !b.startInclusive);
    }
}
