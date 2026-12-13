package com.msp.cache.swr;

/**
 * Resolution state of a lookup against {@link StaleWhileRevalidateCache}.
 */
public enum SwrState {
    /** Served from cache within {@code freshTtl}. */
    FRESH,
    /** Past {@code freshTtl} but within {@code staleWhileRevalidate}; served stale while revalidating asynchronously. */
    STALE_REVALIDATING,
    /** Origin load failed, but stale entry was within {@code staleIfError} window and served as resilient fallback. */
    STALE_ON_ERROR,
    /** Synchronously loaded fresh value from the origin. */
    LOADED
}
