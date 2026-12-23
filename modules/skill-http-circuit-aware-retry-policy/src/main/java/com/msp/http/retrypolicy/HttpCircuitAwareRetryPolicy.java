package com.msp.http.retrypolicy;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * Decides whether a failed HTTP call should be retried based on HTTP status code,
 * method idempotency, attempt budget, circuit-breaker state, and {@code Retry-After} hint.
 */
public final class HttpCircuitAwareRetryPolicy {

    public record RetryDecision(boolean shouldRetry, Duration delay, String reason) {}

    private static final Set<Integer> RETRYABLE_STATUSES = Set.of(408, 429, 502, 503, 504);
    private static final Set<String> IDEMPOTENT_METHODS = Set.of("GET", "HEAD", "PUT", "DELETE", "OPTIONS", "TRACE");

    private final int maxAttempts;
    private final Duration baseDelay;
    private final Duration maxDelay;

    public HttpCircuitAwareRetryPolicy(int maxAttempts, Duration baseDelay, Duration maxDelay) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        this.maxAttempts = maxAttempts;
        this.baseDelay = baseDelay;
        this.maxDelay = maxDelay;
    }

    public RetryDecision decide(
            String httpMethod, int statusCode, int currentAttempt,
            boolean circuitOpen, Duration retryAfterHeader) {
        if (circuitOpen) {
            return new RetryDecision(false, Duration.ZERO, "Circuit breaker is OPEN");
        }
        if (currentAttempt >= maxAttempts) {
            return new RetryDecision(false, Duration.ZERO, "Max attempts exhausted");
        }
        String method = httpMethod == null ? "" : httpMethod.toUpperCase(Locale.ROOT);
        if (!IDEMPOTENT_METHODS.contains(method) && statusCode != 429 && statusCode != 503) {
            return new RetryDecision(false, Duration.ZERO, "Non-idempotent method " + method + " not retryable for " + statusCode);
        }
        if (!RETRYABLE_STATUSES.contains(statusCode)) {
            return new RetryDecision(false, Duration.ZERO, "Status " + statusCode + " is not retryable");
        }
        Duration computed = baseDelay.multipliedBy(1L << Math.min(currentAttempt - 1, 10));
        if (retryAfterHeader != null && retryAfterHeader.compareTo(computed) > 0) {
            computed = retryAfterHeader;
        }
        if (computed.compareTo(maxDelay) > 0) {
            computed = maxDelay;
        }
        return new RetryDecision(true, computed, "Retryable status " + statusCode);
    }
}
