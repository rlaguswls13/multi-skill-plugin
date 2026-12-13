package com.msp.http.sunset;

/**
 * Evaluated lifecycle state of an HTTP API endpoint based on {@code Deprecation} and {@code Sunset} headers.
 */
public enum ApiLifecycleStatus {
    /** Endpoint is active (not deprecated and sunset not reached). */
    ACTIVE,
    /** Endpoint is deprecated (either {@code Deprecation: true} or deprecation date has passed), but not yet sunset. */
    DEPRECATED,
    /** Endpoint has reached or passed its RFC 8594 {@code Sunset} timestamp. */
    SUNSET_PASSED
}
