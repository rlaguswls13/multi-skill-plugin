package com.msp.cache.swr;

/**
 * Immutable metrics snapshot for {@link StaleWhileRevalidateCache}.
 */
public record SwrStats(
        long freshHits,
        long staleWhileRevalidateHits,
        long staleOnErrorHits,
        long originLoads,
        long asyncRevalidations,
        long revalidationFailures,
        long deduplicatedRevalidations,
        long evictions
) {
    /**
     * Returns total number of lookups served from cache (fresh + stale).
     */
    public long totalCacheServes() {
        return freshHits + staleWhileRevalidateHits + staleOnErrorHits;
    }
}
