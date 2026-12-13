package com.msp.cache.writethrough;

/**
 * Immutable snapshot of {@link WriteThroughCache} operational metrics.
 */
public record WriteThroughStats(
        long hits,
        long misses,
        long loads,
        long coalescedLoads,
        long writes,
        long deletes,
        long evictions,
        long expirations
) {
    /**
     * Returns cache hit ratio in {@code [0.0, 1.0]}.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) hits / total;
    }
}
