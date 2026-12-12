package com.msp.cache.arc;

/**
 * Immutable snapshot of {@link ArcCache} performance, list occupancy, and adaptive target {@code p}.
 */
public record ArcCacheStats(
        long hits,
        long misses,
        long evictions,
        long b1Hits,
        long b2Hits,
        int size,
        int t1Size,
        int t2Size,
        int b1Size,
        int b2Size,
        int targetP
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
