package com.msp.cache.writebehind;

/**
 * Immutable snapshot of {@link WriteBehindCache} read/write, coalescing, and flush metrics.
 */
public record WriteBehindStats(
        long hits,
        long misses,
        long writes,
        long coalescedWrites,
        long evictions,
        long flushes,
        long flushedEntries,
        long failedFlushes,
        int size,
        int dirtyCount
) {
    /**
     * Returns the cache hit ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no lookups occurred.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) hits / total;
    }

    /**
     * Returns the fraction of writes absorbed by coalescing in {@code [0.0, 1.0]}, or {@code 0.0} if no writes occurred.
     */
    public double coalescingRatio() {
        return writes == 0 ? 0.0 : (double) coalescedWrites / writes;
    }
}
