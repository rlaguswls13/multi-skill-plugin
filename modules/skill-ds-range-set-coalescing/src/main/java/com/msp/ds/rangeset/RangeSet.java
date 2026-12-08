package com.msp.ds.rangeset;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

/**
 * Coalescing {@code RangeSet} that maintains a sorted collection of disjoint, non-adjacent intervals.
 * <p>
 * Automatically merges overlapping or touching intervals upon {@link #add} and splits intervals
 * cleanly upon {@link #remove}. Supports both continuous domains (e.g., {@code Double}, {@code Instant})
 * and discrete integer/long domains (via {@link #forIntegers()} and {@link #forLongs()}) where adjacent
 * closed intervals such as {@code [1, 3]} and {@code [4, 6]} coalesce into {@code [1, 6]}.
 *
 * @param <T> comparable domain type
 */
public final class RangeSet<T extends Comparable<T>> {

    private final TreeMap<T, Range<T>> ranges = new TreeMap<>();
    private final UnaryOperator<T> nextStep;
    private final UnaryOperator<T> prevStep;

    /**
     * Creates a continuous-domain coalescing {@code RangeSet}.
     */
    public RangeSet() {
        this(null, null);
    }

    /**
     * Creates a discrete-domain coalescing {@code RangeSet} with explicit step functions.
     *
     * @param nextStep returns the immediate successor of a value (or {@code null} if at domain maximum)
     * @param prevStep returns the immediate predecessor of a value (or {@code null} if at domain minimum)
     */
    public RangeSet(UnaryOperator<T> nextStep, UnaryOperator<T> prevStep) {
        if ((nextStep == null) != (prevStep == null)) {
            throw new IllegalArgumentException("nextStep and prevStep must either both be null or both be non-null");
        }
        this.nextStep = nextStep;
        this.prevStep = prevStep;
    }

    /**
     * Creates a discrete {@code RangeSet<Integer>} that coalesces adjacent integer ranges (e.g. {@code [1, 3]} + {@code [4, 5]} -> {@code [1, 5]}).
     */
    public static RangeSet<Integer> forIntegers() {
        return new RangeSet<>(
                v -> v == Integer.MAX_VALUE ? null : v + 1,
                v -> v == Integer.MIN_VALUE ? null : v - 1
        );
    }

    /**
     * Creates a discrete {@code RangeSet<Long>} that coalesces adjacent long ranges.
     */
    public static RangeSet<Long> forLongs() {
        return new RangeSet<>(
                v -> v == Long.MAX_VALUE ? null : v + 1L,
                v -> v == Long.MIN_VALUE ? null : v - 1L
        );
    }

    /**
     * Adds the closed interval {@code [start, end]} and coalesces any overlapping or adjacent intervals.
     */
    public void add(T start, T end) {
        add(Range.closed(start, end));
    }

    /**
     * Adds {@code range} and coalesces any overlapping or adjacent intervals.
     */
    public void add(Range<T> range) {
        Objects.requireNonNull(range, "range must not be null");
        Range<T> normalized = normalize(range);
        if (normalized == null) {
            return;
        }

        Range<T> merged = normalized;
        List<T> keysToRemove = new ArrayList<>();

        Map.Entry<T, Range<T>> floor = ranges.floorEntry(merged.start());
        T scanFrom = merged.start();
        if (floor != null && canCoalesce(floor.getValue(), merged)) {
            scanFrom = floor.getKey();
        }

        for (Map.Entry<T, Range<T>> entry : ranges.tailMap(scanFrom, true).entrySet()) {
            Range<T> existing = entry.getValue();
            if (canCoalesce(existing, merged)) {
                merged = merged.span(existing);
                keysToRemove.add(entry.getKey());
            } else {
                break;
            }
        }

        for (T key : keysToRemove) {
            ranges.remove(key);
        }
        ranges.put(merged.start(), merged);
    }

    /**
     * Removes the closed interval {@code [start, end]} from this set, trimming or splitting existing intervals as needed.
     */
    public void remove(T start, T end) {
        remove(Range.closed(start, end));
    }

    /**
     * Removes {@code range} from this set, trimming or splitting existing intervals as needed.
     */
    public void remove(Range<T> range) {
        Objects.requireNonNull(range, "range must not be null");
        Range<T> target = normalize(range);
        if (target == null || ranges.isEmpty()) {
            return;
        }

        List<T> keysToRemove = new ArrayList<>();
        List<Range<T>> remainders = new ArrayList<>();

        Map.Entry<T, Range<T>> floor = ranges.floorEntry(target.start());
        T scanFrom = target.start();
        if (floor != null && floor.getValue().overlaps(target)) {
            scanFrom = floor.getKey();
        }

        for (Map.Entry<T, Range<T>> entry : ranges.tailMap(scanFrom, true).entrySet()) {
            Range<T> existing = entry.getValue();
            if (!existing.overlaps(target)) {
                break;
            }
            keysToRemove.add(entry.getKey());

            Range<T> leftPart = computeLeftRemainder(existing, target);
            if (leftPart != null) {
                remainders.add(leftPart);
            }
            Range<T> rightPart = computeRightRemainder(existing, target);
            if (rightPart != null) {
                remainders.add(rightPart);
            }
        }

        for (T key : keysToRemove) {
            ranges.remove(key);
        }
        for (Range<T> rem : remainders) {
            ranges.put(rem.start(), rem);
        }
    }

    /**
     * Returns {@code true} if {@code value} is contained in any interval of this set in O(log N) time.
     */
    public boolean contains(T value) {
        Objects.requireNonNull(value, "value must not be null");
        Map.Entry<T, Range<T>> floor = ranges.floorEntry(value);
        return floor != null && floor.getValue().contains(value);
    }

    /**
     * Returns {@code true} if the closed interval {@code [start, end]} is completely enclosed by a single coalesced interval in this set.
     */
    public boolean encloses(T start, T end) {
        return encloses(Range.closed(start, end));
    }

    /**
     * Returns {@code true} if {@code range} is completely enclosed by a single coalesced interval in this set in O(log N) time.
     */
    public boolean encloses(Range<T> range) {
        Objects.requireNonNull(range, "range must not be null");
        Range<T> normalized = normalize(range);
        if (normalized == null) {
            return true;
        }
        Map.Entry<T, Range<T>> floor = ranges.floorEntry(normalized.start());
        return floor != null && floor.getValue().encloses(normalized);
    }

    /**
     * Returns the coalesced interval containing {@code value}, if any.
     */
    public Optional<Range<T>> rangeContaining(T value) {
        Objects.requireNonNull(value, "value must not be null");
        Map.Entry<T, Range<T>> floor = ranges.floorEntry(value);
        if (floor != null && floor.getValue().contains(value)) {
            return Optional.of(floor.getValue());
        }
        return Optional.empty();
    }

    /**
     * Returns an unmodifiable list of all coalesced intervals in ascending order.
     */
    public List<Range<T>> asRanges() {
        return List.copyOf(ranges.values());
    }

    /**
     * Returns the minimal interval enclosing all ranges in this set, or {@link Optional#empty()} if empty.
     */
    public Optional<Range<T>> span() {
        if (ranges.isEmpty()) {
            return Optional.empty();
        }
        Range<T> first = ranges.firstEntry().getValue();
        Range<T> last = ranges.lastEntry().getValue();
        return Optional.of(new Range<>(first.start(), last.end(), first.startInclusive(), last.endInclusive()));
    }

    public int size() {
        return ranges.size();
    }

    public boolean isEmpty() {
        return ranges.isEmpty();
    }

    public void clear() {
        ranges.clear();
    }

    private boolean isDiscrete() {
        return nextStep != null;
    }

    private Range<T> normalize(Range<T> range) {
        if (!isDiscrete()) {
            return range;
        }
        T start = range.start();
        T end = range.end();
        if (!range.startInclusive()) {
            start = nextStep.apply(start);
            if (start == null) {
                return null;
            }
        }
        if (!range.endInclusive()) {
            end = prevStep.apply(end);
            if (end == null) {
                return null;
            }
        }
        if (start.compareTo(end) > 0) {
            return null;
        }
        return Range.closed(start, end);
    }

    private boolean canCoalesce(Range<T> a, Range<T> b) {
        if (a.isConnected(b)) {
            return true;
        }
        if (!isDiscrete()) {
            return false;
        }
        // In discrete mode all stored/normalized ranges are closed [start, end]
        T aNext = nextStep.apply(a.end());
        if (aNext != null && aNext.compareTo(b.start()) == 0) {
            return true;
        }
        T bNext = nextStep.apply(b.end());
        return bNext != null && bNext.compareTo(a.start()) == 0;
    }

    private Range<T> computeLeftRemainder(Range<T> existing, Range<T> target) {
        int cmp = existing.start().compareTo(target.start());
        if (cmp > 0) {
            return null;
        }
        if (cmp == 0 && (!existing.startInclusive() || target.startInclusive())) {
            return null;
        }
        if (isDiscrete()) {
            T newEnd = prevStep.apply(target.start());
            if (newEnd == null || existing.start().compareTo(newEnd) > 0) {
                return null;
            }
            return Range.closed(existing.start(), newEnd);
        }
        return new Range<>(existing.start(), target.start(), existing.startInclusive(), !target.startInclusive());
    }

    private Range<T> computeRightRemainder(Range<T> existing, Range<T> target) {
        int cmp = existing.end().compareTo(target.end());
        if (cmp < 0) {
            return null;
        }
        if (cmp == 0 && (!existing.endInclusive() || target.endInclusive())) {
            return null;
        }
        if (isDiscrete()) {
            T newStart = nextStep.apply(target.end());
            if (newStart == null || newStart.compareTo(existing.end()) > 0) {
                return null;
            }
            return Range.closed(newStart, existing.end());
        }
        return new Range<>(target.end(), existing.end(), !target.endInclusive(), existing.endInclusive());
    }
}
