package com.msp.prob.misragries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Streaming Top-K Heavy Hitters summary using the Misra-Gries algorithm with weighted updates
 * and Agarwal et al. mergeability.
 *
 * <p>With {@code k} counters over a stream of total weight {@code N}, every item's estimated
 * count {@code f_hat} satisfies {@code f - N / (k + 1) <= f_hat <= f}, where {@code f} is
 * the item's true frequency. Any item appearing strictly more than {@code N / (k + 1)} times
 * is guaranteed to be present in the summary.
 *
 * @param <T> stream element type (must implement proper {@code equals} and {@code hashCode})
 */
public final class MisraGriesSummary<T> {

    private final int maxCounters;
    private final Map<T, Long> counters;
    private long totalCount;

    /**
     * Creates a new Misra-Gries summary with at most {@code maxCounters} tracked items.
     *
     * @param maxCounters maximum number of counters {@code k} (must be >= 1)
     */
    public MisraGriesSummary(int maxCounters) {
        if (maxCounters < 1) {
            throw new IllegalArgumentException("maxCounters must be >= 1, got: " + maxCounters);
        }
        this.maxCounters = maxCounters;
        this.counters = new HashMap<>(Math.min(maxCounters * 2, 1024));
        this.totalCount = 0L;
    }

    /**
     * Records a single occurrence of {@code item}.
     */
    public void add(T item) {
        add(item, 1L);
    }

    /**
     * Records {@code count} occurrences of {@code item} in O(k) worst-case time regardless of {@code count}.
     *
     * @param item  non-null stream element
     * @param count positive increment (must be >= 1)
     */
    public void add(T item, long count) {
        Objects.requireNonNull(item, "item must not be null");
        if (count <= 0L) {
            throw new IllegalArgumentException("count must be > 0, got: " + count);
        }
        this.totalCount = Math.addExact(this.totalCount, count);

        Long existing = counters.get(item);
        if (existing != null) {
            counters.put(item, Math.addExact(existing, count));
            return;
        }

        if (counters.size() < maxCounters) {
            counters.put(item, count);
            return;
        }

        long minVal = Long.MAX_VALUE;
        for (long v : counters.values()) {
            if (v < minVal) {
                minVal = v;
            }
        }

        long delta = Math.min(count, minVal);
        Iterator<Map.Entry<T, Long>> it = counters.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<T, Long> entry = it.next();
            long updated = entry.getValue() - delta;
            if (updated <= 0L) {
                it.remove();
            } else {
                entry.setValue(updated);
            }
        }

        long remainder = count - delta;
        if (remainder > 0L) {
            counters.put(item, remainder);
        }
    }

    /**
     * Merges {@code other} into this summary using the mergeable Misra-Gries algorithm
     * (Agarwal et al.), preserving the {@code N / (k + 1)} error bound.
     *
     * @param other another summary to merge into this one (must not be null)
     * @return this summary for fluent chaining
     */
    public MisraGriesSummary<T> merge(MisraGriesSummary<T> other) {
        Objects.requireNonNull(other, "other summary must not be null");
        // Snapshot other to safely support self-merge (a.merge(a))
        Map<T, Long> otherSnapshot = new HashMap<>(other.counters);
        long otherTotal = other.totalCount;

        for (Map.Entry<T, Long> entry : otherSnapshot.entrySet()) {
            counters.merge(entry.getKey(), entry.getValue(), Math::addExact);
        }
        this.totalCount = Math.addExact(this.totalCount, otherTotal);

        if (counters.size() > maxCounters) {
            List<Long> values = new ArrayList<>(counters.values());
            values.sort(Comparator.reverseOrder());
            long decrement = values.get(maxCounters);

            Iterator<Map.Entry<T, Long>> it = counters.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<T, Long> entry = it.next();
                long updated = entry.getValue() - decrement;
                if (updated <= 0L) {
                    it.remove();
                } else {
                    entry.setValue(updated);
                }
            }
        }
        return this;
    }

    /**
     * Creates a new merged summary from {@code first} and {@code second} without mutating either.
     * The resulting summary uses {@code Math.max(first.maxCounters(), second.maxCounters())}.
     */
    public static <T> MisraGriesSummary<T> combine(MisraGriesSummary<T> first, MisraGriesSummary<T> second) {
        Objects.requireNonNull(first, "first summary must not be null");
        Objects.requireNonNull(second, "second summary must not be null");
        MisraGriesSummary<T> combined = new MisraGriesSummary<>(Math.max(first.maxCounters, second.maxCounters));
        combined.merge(first);
        combined.merge(second);
        return combined;
    }

    /**
     * Returns all currently tracked heavy hitters sorted by {@code estimatedCount} descending
     * (ties broken lexicographically by {@code String.valueOf(item)}).
     */
    public List<HeavyHitter<T>> topK() {
        return topK(counters.size());
    }

    /**
     * Returns up to {@code limit} heavy hitters sorted by {@code estimatedCount} descending.
     *
     * @param limit maximum number of entries to return (must be >= 0)
     */
    public List<HeavyHitter<T>> topK(int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("limit must be >= 0, got: " + limit);
        }
        if (limit == 0 || counters.isEmpty()) {
            return List.of();
        }
        List<HeavyHitter<T>> result = new ArrayList<>(counters.size());
        for (Map.Entry<T, Long> entry : counters.entrySet()) {
            result.add(new HeavyHitter<>(entry.getKey(), entry.getValue()));
        }
        result.sort(Comparator
                .<HeavyHitter<T>>comparingLong(HeavyHitter::estimatedCount).reversed()
                .thenComparing(h -> String.valueOf(h.item())));
        int end = Math.min(limit, result.size());
        return List.copyOf(result.subList(0, end));
    }

    /**
     * Returns the estimated frequency for {@code item}, or {@code 0} if not currently tracked.
     */
    public long estimate(T item) {
        Objects.requireNonNull(item, "item must not be null");
        return counters.getOrDefault(item, 0L);
    }

    /**
     * Returns the maximum possible underestimation error {@code floor(N / (k + 1))}.
     */
    public long maxErrorBound() {
        return totalCount / (maxCounters + 1L);
    }

    public int maxCounters() {
        return maxCounters;
    }

    public long totalCount() {
        return totalCount;
    }

    public int activeCounterCount() {
        return counters.size();
    }

    public boolean isEmpty() {
        return totalCount == 0L;
    }

    public void reset() {
        counters.clear();
        totalCount = 0L;
    }
}
