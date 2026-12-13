package com.msp.prob.spacesaving;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Space-Saving (Stream-Summary) accuracy-prioritized streaming Top-K Heavy Hitters tracker.
 *
 * <p>Maintains at most {@code capacity} ({@code k}) monitored counters. When a new item arrives
 * while the summary is full, the monitored item with the smallest count {@code minCount} is
 * evicted and replaced by the new item with count {@code minCount + weight} and error
 * {@code minCount}.
 *
 * <p>Guarantees (Metwally, Agrawal, El Abbadi 2005):
 * <ul>
 *   <li>Every item with true frequency {@code > N / k} is guaranteed to be monitored.</li>
 *   <li>For every monitored item: {@code estimatedCount - maxError <= trueCount <= estimatedCount}.</li>
 *   <li>{@code maxError <= floor(N / k)}.</li>
 * </ul>
 *
 * @param <T> element type (must implement {@code equals} and {@code hashCode})
 */
public final class SpaceSavingSummary<T> {

    private static final class Counter {
        long count;
        long error;

        Counter(long count, long error) {
            this.count = count;
            this.error = error;
        }
    }

    private final int capacity;
    private final LinkedHashMap<T, Counter> counters;
    private long totalCount;

    public SpaceSavingSummary(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1: " + capacity);
        }
        this.capacity = capacity;
        this.counters = new LinkedHashMap<>(Math.min(capacity * 2, 1024));
        this.totalCount = 0L;
    }

    public static <T> SpaceSavingSummary<T> create(int capacity) {
        return new SpaceSavingSummary<>(capacity);
    }

    /**
     * Records a single occurrence of {@code item}.
     */
    public void add(T item) {
        add(item, 1L);
    }

    /**
     * Records {@code weight} occurrences of {@code item}.
     */
    public void add(T item, long weight) {
        Objects.requireNonNull(item, "item must not be null");
        if (weight <= 0L) {
            throw new IllegalArgumentException("weight must be >= 1: " + weight);
        }
        totalCount = Math.addExact(totalCount, weight);

        Counter existing = counters.get(item);
        if (existing != null) {
            existing.count = Math.addExact(existing.count, weight);
            return;
        }

        if (counters.size() < capacity) {
            counters.put(item, new Counter(weight, 0L));
            return;
        }

        // Evict the monitored item with the minimum count (deterministic tie-break: smallest count,
        // then largest error, then earliest insertion order in LinkedHashMap).
        T minKey = null;
        Counter minCounter = null;
        for (Map.Entry<T, Counter> entry : counters.entrySet()) {
            Counter c = entry.getValue();
            if (minCounter == null
                    || c.count < minCounter.count
                    || (c.count == minCounter.count && c.error > minCounter.error)) {
                minKey = entry.getKey();
                minCounter = c;
            }
        }

        long evictedCount = minCounter.count;
        counters.remove(minKey);
        counters.put(item, new Counter(Math.addExact(evictedCount, weight), evictedCount));
    }

    /**
     * Returns the top {@code k} monitored items sorted by estimated count descending,
     * then max error ascending, then string representation ascending for determinism.
     */
    public List<SpaceSavingEntry<T>> topK(int k) {
        if (k < 0) {
            throw new IllegalArgumentException("k must be >= 0: " + k);
        }
        if (k == 0 || counters.isEmpty()) {
            return List.of();
        }
        List<SpaceSavingEntry<T>> list = sortedEntries();
        return List.copyOf(list.subList(0, Math.min(k, list.size())));
    }

    /**
     * Returns all monitored items sorted by estimated count descending.
     */
    public List<SpaceSavingEntry<T>> topK() {
        return topK(counters.size());
    }

    /**
     * Returns all monitored items whose estimated count meets or exceeds
     * {@code ceil(supportRatio * totalCount)}.
     *
     * <p>When {@code supportRatio > 1.0 / capacity}, all true heavy hitters with frequency
     * {@code >= supportRatio * totalCount} are guaranteed to be included (100% recall).
     */
    public List<SpaceSavingEntry<T>> frequentItems(double supportRatio) {
        if (!Double.isFinite(supportRatio) || supportRatio <= 0.0 || supportRatio > 1.0) {
            throw new IllegalArgumentException("supportRatio must be in (0.0, 1.0]: " + supportRatio);
        }
        if (totalCount == 0L) {
            return List.of();
        }
        long threshold = (long) Math.ceil(supportRatio * totalCount);
        List<SpaceSavingEntry<T>> result = new ArrayList<>();
        for (SpaceSavingEntry<T> entry : sortedEntries()) {
            if (entry.estimatedCount() >= threshold) {
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    /**
     * Returns the current estimate for {@code item}, if monitored.
     */
    public Optional<SpaceSavingEntry<T>> estimate(T item) {
        Objects.requireNonNull(item, "item must not be null");
        Counter c = counters.get(item);
        if (c == null) {
            return Optional.empty();
        }
        return Optional.of(new SpaceSavingEntry<>(item, c.count, c.error));
    }

    /**
     * Merges {@code other} into a new {@link SpaceSavingSummary} while preserving
     * the Space-Saving error invariants across both streams.
     */
    public SpaceSavingSummary<T> merge(SpaceSavingSummary<T> other) {
        return combine(this, other);
    }

    /**
     * Combines two {@link SpaceSavingSummary} instances of equal capacity into a new summary.
     */
    public static <T> SpaceSavingSummary<T> combine(
            SpaceSavingSummary<T> first, SpaceSavingSummary<T> second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        if (first.capacity != second.capacity) {
            throw new IllegalArgumentException(
                    "Cannot merge summaries with different capacities: "
                            + first.capacity + " vs " + second.capacity);
        }

        long m1 = first.counters.size() < first.capacity ? 0L : first.minMonitoredCount();
        long m2 = second.counters.size() < second.capacity ? 0L : second.minMonitoredCount();

        Set<T> allKeys = new LinkedHashSet<>(first.counters.keySet());
        allKeys.addAll(second.counters.keySet());

        List<SpaceSavingEntry<T>> candidates = new ArrayList<>(allKeys.size());
        for (T key : allKeys) {
            Counter c1 = first.counters.get(key);
            Counter c2 = second.counters.get(key);
            long count;
            long error;
            if (c1 != null && c2 != null) {
                count = Math.addExact(c1.count, c2.count);
                error = Math.addExact(c1.error, c2.error);
            } else if (c1 != null) {
                count = Math.addExact(c1.count, m2);
                error = Math.addExact(c1.error, m2);
            } else {
                count = Math.addExact(c2.count, m1);
                error = Math.addExact(c2.error, m1);
            }
            candidates.add(new SpaceSavingEntry<>(key, count, error));
        }

        candidates.sort(entryComparator());

        SpaceSavingSummary<T> merged = new SpaceSavingSummary<>(first.capacity);
        merged.totalCount = Math.addExact(first.totalCount, second.totalCount);
        int limit = Math.min(first.capacity, candidates.size());
        for (int i = 0; i < limit; i++) {
            SpaceSavingEntry<T> e = candidates.get(i);
            merged.counters.put(e.item(), new Counter(e.estimatedCount(), e.maxError()));
        }
        return merged;
    }

    public int capacity() {
        return capacity;
    }

    public int trackedSize() {
        return counters.size();
    }

    public long totalCount() {
        return totalCount;
    }

    public long minMonitoredCount() {
        if (counters.isEmpty()) {
            return 0L;
        }
        long min = Long.MAX_VALUE;
        for (Counter c : counters.values()) {
            if (c.count < min) {
                min = c.count;
            }
        }
        return min;
    }

    /**
     * Theoretical upper bound on any entry's overestimation error: {@code floor(totalCount / capacity)}.
     */
    public long maxErrorBound() {
        return totalCount / capacity;
    }

    private List<SpaceSavingEntry<T>> sortedEntries() {
        List<SpaceSavingEntry<T>> list = new ArrayList<>(counters.size());
        for (Map.Entry<T, Counter> entry : counters.entrySet()) {
            list.add(new SpaceSavingEntry<>(entry.getKey(), entry.getValue().count, entry.getValue().error));
        }
        list.sort(entryComparator());
        return list;
    }

    private static <T> Comparator<SpaceSavingEntry<T>> entryComparator() {
        return Comparator.<SpaceSavingEntry<T>>comparingLong(SpaceSavingEntry::estimatedCount).reversed()
                .thenComparingLong(SpaceSavingEntry::maxError)
                .thenComparing(e -> String.valueOf(e.item()));
    }
}
