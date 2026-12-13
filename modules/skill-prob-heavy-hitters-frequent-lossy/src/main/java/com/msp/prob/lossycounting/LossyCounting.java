package com.msp.prob.lossycounting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Manku-Motwani (2002) Lossy Counting streaming frequent items detector.
 *
 * <p>Divides the incoming stream into logical buckets of width {@code w = ceil(1 / epsilon)}.
 * At each bucket boundary, entries satisfying {@code count + delta <= currentBucket} are pruned,
 * bounding memory to {@code O((1 / epsilon) * log(epsilon * N))}.
 *
 * <p>Guarantees for support threshold {@code s} and error {@code epsilon}:
 * <ul>
 *   <li>Zero false negatives: every item with true frequency {@code >= s * N} is output.</li>
 *   <li>Bounded false positives: no item with true frequency {@code < (s - epsilon) * N} is output.</li>
 *   <li>Estimated frequencies are underestimated by at most {@code epsilon * N}.</li>
 * </ul>
 *
 * @param <T> element type
 */
public final class LossyCounting<T> {

    private static final class BucketEntry {
        long count;
        final long delta;

        BucketEntry(long count, long delta) {
            this.count = count;
            this.delta = delta;
        }
    }

    private final double epsilon;
    private final double supportThreshold;
    private final long bucketWidth;
    private final LinkedHashMap<T, BucketEntry> entries;
    private long totalCount;
    private long currentBucket;
    private long pruneCount;

    public LossyCounting(double epsilon, double supportThreshold) {
        if (!Double.isFinite(epsilon) || epsilon <= 0.0 || epsilon >= 1.0) {
            throw new IllegalArgumentException("epsilon must be in (0.0, 1.0): " + epsilon);
        }
        if (!Double.isFinite(supportThreshold) || supportThreshold <= epsilon || supportThreshold > 1.0) {
            throw new IllegalArgumentException(
                    "supportThreshold must be in (epsilon, 1.0]: support=" + supportThreshold
                            + ", epsilon=" + epsilon);
        }
        this.epsilon = epsilon;
        this.supportThreshold = supportThreshold;
        this.bucketWidth = (long) Math.ceil(1.0 / epsilon);
        this.entries = new LinkedHashMap<>();
        this.totalCount = 0L;
        this.currentBucket = 1L;
        this.pruneCount = 0L;
    }

    public static <T> LossyCounting<T> create(double epsilon, double supportThreshold) {
        return new LossyCounting<>(epsilon, supportThreshold);
    }

    /**
     * Records a single occurrence of {@code item}, pruning at bucket boundaries.
     */
    public void add(T item) {
        add(item, 1L);
    }

    /**
     * Records {@code count} occurrences of {@code item}, preserving exact bucket-boundary
     * pruning semantics in {@code O(bucket boundaries crossed)}.
     */
    public void add(T item, long count) {
        Objects.requireNonNull(item, "item must not be null");
        if (count <= 0L) {
            throw new IllegalArgumentException("count must be >= 1: " + count);
        }

        long remaining = count;
        while (remaining > 0L) {
            long untilBoundary = bucketWidth - (totalCount % bucketWidth);
            long step = Math.min(remaining, untilBoundary);

            BucketEntry existing = entries.get(item);
            if (existing != null) {
                existing.count = Math.addExact(existing.count, step);
            } else {
                entries.put(item, new BucketEntry(step, currentBucket - 1L));
            }

            totalCount = Math.addExact(totalCount, step);
            remaining -= step;

            if (totalCount % bucketWidth == 0L) {
                pruneCurrentBucket();
                currentBucket++;
            }
        }
    }

    private void pruneCurrentBucket() {
        Iterator<Map.Entry<T, BucketEntry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            BucketEntry e = it.next().getValue();
            if (e.count + e.delta <= currentBucket) {
                it.remove();
            }
        }
        pruneCount++;
    }

    /**
     * Returns all frequent items meeting the configured {@code supportThreshold}.
     */
    public List<LossyEntry<T>> frequentItems() {
        return frequentItems(this.supportThreshold);
    }

    /**
     * Returns all items whose estimated count satisfies
     * {@code estimatedCount >= (threshold - epsilon) * totalCount}.
     */
    public List<LossyEntry<T>> frequentItems(double threshold) {
        if (!Double.isFinite(threshold) || threshold <= epsilon || threshold > 1.0) {
            throw new IllegalArgumentException(
                    "threshold must be in (epsilon, 1.0]: threshold=" + threshold + ", epsilon=" + epsilon);
        }
        if (totalCount == 0L) {
            return List.of();
        }
        double cutoff = (threshold - epsilon) * totalCount;
        List<LossyEntry<T>> result = new ArrayList<>();
        for (Map.Entry<T, BucketEntry> entry : entries.entrySet()) {
            BucketEntry b = entry.getValue();
            if (b.count >= cutoff) {
                result.add(new LossyEntry<>(entry.getKey(), b.count, b.delta));
            }
        }
        result.sort(entryComparator());
        return List.copyOf(result);
    }

    /**
     * Returns all currently tracked (unpruned) entries sorted by estimated count descending.
     */
    public List<LossyEntry<T>> allTracked() {
        List<LossyEntry<T>> result = new ArrayList<>(entries.size());
        for (Map.Entry<T, BucketEntry> entry : entries.entrySet()) {
            BucketEntry b = entry.getValue();
            result.add(new LossyEntry<>(entry.getKey(), b.count, b.delta));
        }
        result.sort(entryComparator());
        return List.copyOf(result);
    }

    /**
     * Returns the current entry for {@code item}, if still tracked.
     */
    public Optional<LossyEntry<T>> estimate(T item) {
        Objects.requireNonNull(item, "item must not be null");
        BucketEntry b = entries.get(item);
        if (b == null) {
            return Optional.empty();
        }
        return Optional.of(new LossyEntry<>(item, b.count, b.delta));
    }

    public double epsilon() {
        return epsilon;
    }

    public double supportThreshold() {
        return supportThreshold;
    }

    public long bucketWidth() {
        return bucketWidth;
    }

    public long currentBucket() {
        return currentBucket;
    }

    public long totalCount() {
        return totalCount;
    }

    public int trackedSize() {
        return entries.size();
    }

    public long pruneCount() {
        return pruneCount;
    }

    private static <T> Comparator<LossyEntry<T>> entryComparator() {
        return Comparator.<LossyEntry<T>>comparingLong(LossyEntry::estimatedCount).reversed()
                .thenComparingLong(LossyEntry::maxError)
                .thenComparing(e -> String.valueOf(e.item()));
    }
}
