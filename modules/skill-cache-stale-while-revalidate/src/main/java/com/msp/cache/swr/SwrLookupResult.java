package com.msp.cache.swr;

import java.util.Objects;

/**
 * Lookup result carrying both the resolved value and its RFC 5861 freshness {@link SwrState}.
 */
public record SwrLookupResult<V>(V value, SwrState state) {

    public SwrLookupResult {
        Objects.requireNonNull(state, "state must not be null");
    }

    /**
     * Returns {@code true} if the returned value was served stale (either while revalidating or on origin error).
     */
    public boolean isStale() {
        return state == SwrState.STALE_REVALIDATING || state == SwrState.STALE_ON_ERROR;
    }
}
