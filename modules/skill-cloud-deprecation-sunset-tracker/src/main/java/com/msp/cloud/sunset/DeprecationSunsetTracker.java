package com.msp.cloud.sunset;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks deprecated API endpoints, generates RFC 8594 {@code Deprecation}/{@code Sunset}/{@code Link}
 * HTTP headers, and records per-endpoint/per-client usage telemetry.
 */
public final class DeprecationSunsetTracker {

    public record EndpointPolicy(String endpoint, Instant deprecatedAt, Instant sunsetAt, String successorUrl) {}

    public record AccessAdvice(boolean deprecated, boolean pastSunset, Map<String, String> headers) {}

    private final Clock clock;
    private final Map<String, EndpointPolicy> policies = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> hitCounts = new ConcurrentHashMap<>();

    public DeprecationSunsetTracker(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public DeprecationSunsetTracker register(String endpoint, Instant deprecatedAt, Instant sunsetAt, String successorUrl) {
        Objects.requireNonNull(endpoint, "endpoint must not be null");
        Objects.requireNonNull(deprecatedAt, "deprecatedAt must not be null");
        Objects.requireNonNull(sunsetAt, "sunsetAt must not be null");
        policies.put(endpoint, new EndpointPolicy(endpoint, deprecatedAt, sunsetAt, successorUrl));
        return this;
    }

    public AccessAdvice recordAndAdvise(String endpoint, String clientId) {
        EndpointPolicy policy = policies.get(endpoint);
        if (policy == null) {
            return new AccessAdvice(false, false, Map.of());
        }
        String key = endpoint + "|" + (clientId == null ? "anonymous" : clientId);
        hitCounts.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();

        Instant now = clock.instant();
        boolean pastSunset = !now.isBefore(policy.sunsetAt());
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Deprecation", "@" + policy.deprecatedAt().getEpochSecond());
        headers.put("Sunset", DateTimeFormatter.RFC_1123_DATE_TIME.format(policy.sunsetAt().atOffset(ZoneOffset.UTC)));
        if (policy.successorUrl() != null && !policy.successorUrl().isBlank()) {
            headers.put("Link", "<" + policy.successorUrl() + ">; rel=\"successor-version\"");
        }
        return new AccessAdvice(true, pastSunset, Map.copyOf(headers));
    }

    public long hitCount(String endpoint, String clientId) {
        AtomicLong counter = hitCounts.get(endpoint + "|" + (clientId == null ? "anonymous" : clientId));
        return counter == null ? 0L : counter.get();
    }
}
