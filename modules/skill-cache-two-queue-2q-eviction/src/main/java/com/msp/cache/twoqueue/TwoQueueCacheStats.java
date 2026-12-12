package com.msp.cache.twoqueue;

/**
 * Immutable snapshot of {@link TwoQueueCache} performance and queue occupancy metrics.
 */
public record TwoQueueCacheStats(
        long hits,
        long misses,
        long evictions,
        long promotions,
        long ghostHits,
        int size,
        int a1InSize,
        int a1OutSize,
        int amSize
) {
    /**
     * Returns the cache hit ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no lookups occurred.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) hits / total;
    }

    /**
     * Returns the cache miss ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no lookups occurred.
     */
    public double missRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) misses / total;
    }
}
