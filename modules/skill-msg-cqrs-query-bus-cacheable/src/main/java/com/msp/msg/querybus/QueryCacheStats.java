package com.msp.msg.querybus;

/**
 * Immutable snapshot of query cache hit, miss, eviction, and invalidation metrics.
 */
public record QueryCacheStats(
        long hits,
        long misses,
        long evictions,
        long invalidations,
        int currentEntries
) {
    /**
     * Returns cache hit ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no cacheable lookups occurred.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0L ? 0.0 : (double) hits / total;
    }
}
