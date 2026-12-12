package com.msp.starter.cacheds;

import com.msp.cache.arc.ArcCache;
import com.msp.cache.clockpro.ClockProCache;
import com.msp.cache.lfu.LfuCache;
import com.msp.cache.s3fifo.S3FifoCache;
import com.msp.cache.twoqueue.TwoQueueCache;
import com.msp.cache.writebehind.WriteBehindCache;
import com.msp.cache.wtinylfu.WTinyLfuCache;
import com.msp.ds.fenwick.FenwickTree;
import com.msp.ds.rangeset.Range;
import com.msp.ds.rangeset.RangeSet;
import com.msp.ds.unionfind.DisjointSet;

import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Unified Facade Kit for {@code starter-cache-datastruct}.
 * <p>
 * Aggregates 10 zero-dependency Java 21 caching and data-structure skills:
 * <ul>
 *     <li>{@link S3FifoCache}: S3-FIFO (Small 10% + Main 90% + Ghost) scan-resistant cache eviction</li>
 *     <li>{@link LfuCache}: Strict O(1) LFU cache with LRU tie-breaker</li>
 *     <li>{@link DisjointSet}: Generic Union-Find with path compression &amp; union-by-rank</li>
 *     <li>{@link FenwickTree}: O(log N) Binary Indexed Tree with range sums &amp; lower-bound search</li>
 *     <li>{@link RangeSet}: Coalescing interval set for continuous and discrete domains</li>
 *     <li>{@link WTinyLfuCache}: Caffeine-inspired W-TinyLFU (Window LRU + 4-bit Count-Min Sketch + SLRU)</li>
 *     <li>{@link ArcCache}: Adaptive Replacement Cache (ARC) dynamically balancing recency &amp; frequency</li>
 *     <li>{@link TwoQueueCache}: 2Q scan-resistant cache (A1in FIFO + A1out ghost + Am LRU)</li>
 *     <li>{@link ClockProCache}: Circular-hand CLOCK-Pro cache tracking hot/cold reference bits</li>
 *     <li>{@link WriteBehindCache}: Coalescing write-behind cache merging dirty mutations into batched flushes</li>
 * </ul>
 */
public final class CacheDataStructKit {

    private CacheDataStructKit() {
    }

    // --- 1. S3-FIFO Scan-Resistant Cache ---

    public static <K, V> S3FifoCache<K, V> newS3FifoCache(int capacity) {
        return new S3FifoCache<>(capacity);
    }

    public static <K, V> S3FifoCache<K, V> newS3FifoCache(int capacity, double smallRatio) {
        return new S3FifoCache<>(capacity, smallRatio);
    }

    // --- 2. Strict O(1) LFU Cache ---

    public static <K, V> LfuCache<K, V> newLfuCache(int capacity) {
        return new LfuCache<>(capacity);
    }

    // --- 3. Disjoint Set Union-Find ---

    public static <T> DisjointSet<T> newDisjointSet() {
        return new DisjointSet<>();
    }

    public static <T> DisjointSet<T> newDisjointSet(Collection<? extends T> elements) {
        return new DisjointSet<>(elements);
    }

    // --- 4. Fenwick Tree (Binary Indexed Tree) ---

    public static FenwickTree newFenwickTree(int size) {
        return new FenwickTree(size);
    }

    public static FenwickTree fenwickTreeOf(long... initialValues) {
        return FenwickTree.of(initialValues);
    }

    // --- 5. Coalescing RangeSet ---

    public static <T extends Comparable<T>> RangeSet<T> newRangeSet() {
        return new RangeSet<>();
    }

    public static RangeSet<Integer> newIntegerRangeSet() {
        return RangeSet.forIntegers();
    }

    public static RangeSet<Long> newLongRangeSet() {
        return RangeSet.forLongs();
    }

    public static <T extends Comparable<T>> Range<T> closedRange(T start, T end) {
        return Range.closed(start, end);
    }

    // --- 6. W-TinyLFU Cache (Batch 2) ---

    public static <K, V> WTinyLfuCache<K, V> newWTinyLfuCache(int capacity) {
        return new WTinyLfuCache<>(capacity);
    }

    public static <K, V> WTinyLfuCache<K, V> newWTinyLfuCache(int capacity, double windowRatio, double protectedRatio) {
        return new WTinyLfuCache<>(capacity, windowRatio, protectedRatio);
    }

    // --- 7. Adaptive Replacement Cache (ARC) ---

    public static <K, V> ArcCache<K, V> newArcCache(int capacity) {
        return new ArcCache<>(capacity);
    }

    // --- 8. 2Q Scan-Resistant Cache ---

    public static <K, V> TwoQueueCache<K, V> newTwoQueueCache(int capacity) {
        return new TwoQueueCache<>(capacity);
    }

    public static <K, V> TwoQueueCache<K, V> newTwoQueueCache(int capacity, double kinRatio, double koutRatio) {
        return new TwoQueueCache<>(capacity, kinRatio, koutRatio);
    }

    // --- 9. CLOCK-Pro Cache ---

    public static <K, V> ClockProCache<K, V> newClockProCache(int capacity) {
        return new ClockProCache<>(capacity);
    }

    // --- 10. Coalescing Write-Behind Cache ---

    public static <K, V> WriteBehindCache<K, V> newWriteBehindCache(
            int capacity,
            int batchThreshold,
            Consumer<Map<K, V>> batchWriter
    ) {
        return new WriteBehindCache<>(capacity, batchThreshold, batchWriter);
    }

    public static <K, V> WriteBehindCache<K, V> newWriteBehindCache(
            int capacity,
            int batchThreshold,
            Duration flushInterval,
            Clock clock,
            Consumer<Map<K, V>> batchWriter
    ) {
        return new WriteBehindCache<>(capacity, batchThreshold, flushInterval, clock, batchWriter);
    }
}
