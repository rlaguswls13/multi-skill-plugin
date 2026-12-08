package com.msp.starter.cacheds;

import com.msp.cache.lfu.LfuCache;
import com.msp.cache.s3fifo.S3FifoCache;
import com.msp.ds.fenwick.FenwickTree;
import com.msp.ds.rangeset.Range;
import com.msp.ds.rangeset.RangeSet;
import com.msp.ds.unionfind.DisjointSet;

import java.util.Collection;

/**
 * Unified Facade Kit for {@code starter-cache-datastruct}.
 * <p>
 * Aggregates 5 zero-dependency Java 21 caching and data-structure skills:
 * <ul>
 *     <li>{@link S3FifoCache}: S3-FIFO (Small 10% + Main 90% + Ghost) scan-resistant cache eviction</li>
 *     <li>{@link LfuCache}: Strict O(1) LFU cache with LRU tie-breaker</li>
 *     <li>{@link DisjointSet}: Generic Union-Find with path compression &amp; union-by-rank</li>
 *     <li>{@link FenwickTree}: O(log N) Binary Indexed Tree with range sums &amp; lower-bound search</li>
 *     <li>{@link RangeSet}: Coalescing interval set for continuous and discrete domains</li>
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
}
