package com.msp.http.cachecontrol;

/**
 * Result of RFC 9111 response cacheability and freshness/staleness evaluation.
 */
public record CacheFreshnessResult(
        Cacheability cacheability,
        FreshnessStatus status,
        long freshnessLifetimeSeconds,
        long currentAgeSeconds,
        long remainingFreshSeconds,
        boolean revalidationRequired
) {
    public enum Cacheability {
        STORABLE,
        PRIVATE_ONLY,
        NO_STORE
    }

    public enum FreshnessStatus {
        FRESH,
        STALE_WHILE_REVALIDATE,
        STALE,
        MUST_REVALIDATE,
        NOT_CACHEABLE
    }

    public boolean isStorable() {
        return cacheability == Cacheability.STORABLE;
    }

    public boolean isFresh() {
        return status == FreshnessStatus.FRESH;
    }
}
