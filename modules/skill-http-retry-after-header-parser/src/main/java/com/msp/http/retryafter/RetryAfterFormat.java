package com.msp.http.retryafter;

/**
 * Format of an RFC 9110 {@code Retry-After} header value.
 */
public enum RetryAfterFormat {
    /** Non-negative decimal integer seconds (e.g., {@code 120}). */
    DELAY_SECONDS,
    /** HTTP-date IMF-fixdate timestamp (e.g., {@code Wed, 21 Oct 2015 07:28:00 GMT}). */
    HTTP_DATE
}
