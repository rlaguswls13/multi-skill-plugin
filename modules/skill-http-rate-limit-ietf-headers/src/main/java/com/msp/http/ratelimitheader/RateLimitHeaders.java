package com.msp.http.ratelimitheader;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builder and parser for IETF RateLimit draft HTTP headers
 * ({@code RateLimit-Limit}, {@code RateLimit-Remaining}, {@code RateLimit-Reset}, {@code RateLimit-Policy})
 * and legacy {@code X-RateLimit-*} headers.
 */
public final class RateLimitHeaders {

    public static final String HEADER_LIMIT = "RateLimit-Limit";
    public static final String HEADER_REMAINING = "RateLimit-Remaining";
    public static final String HEADER_RESET = "RateLimit-Reset";
    public static final String HEADER_POLICY = "RateLimit-Policy";

    public static final String LEGACY_HEADER_LIMIT = "X-RateLimit-Limit";
    public static final String LEGACY_HEADER_REMAINING = "X-RateLimit-Remaining";
    public static final String LEGACY_HEADER_RESET = "X-RateLimit-Reset";

    private final long limit;
    private final long remaining;
    private final long resetSeconds;
    private final List<RateLimitPolicy> policies;

    private RateLimitHeaders(long limit, long remaining, long resetSeconds, List<RateLimitPolicy> policies) {
        if (limit < 0) {
            throw new IllegalArgumentException("limit must be >= 0, got: " + limit);
        }
        if (remaining < 0) {
            throw new IllegalArgumentException("remaining must be >= 0, got: " + remaining);
        }
        if (resetSeconds < 0) {
            throw new IllegalArgumentException("resetSeconds must be >= 0, got: " + resetSeconds);
        }
        this.limit = limit;
        this.remaining = remaining;
        this.resetSeconds = resetSeconds;
        this.policies = List.copyOf(Objects.requireNonNull(policies, "policies"));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static RateLimitHeaders of(long limit, long remaining, long resetSeconds) {
        return new RateLimitHeaders(limit, remaining, resetSeconds, List.of());
    }

    public static RateLimitHeaders of(long limit, long remaining, long resetSeconds, List<RateLimitPolicy> policies) {
        return new RateLimitHeaders(limit, remaining, resetSeconds, policies);
    }

    /**
     * Parses rate-limit headers from a case-insensitive header map.
     * Prefers standard IETF {@code RateLimit-*} headers and automatically falls back to legacy {@code X-RateLimit-*}.
     */
    public static RateLimitHeaders parse(Map<String, String> headers) {
        Objects.requireNonNull(headers, "headers");
        String limitStr = findFirstIgnoreCase(headers, HEADER_LIMIT, LEGACY_HEADER_LIMIT);
        String remainingStr = findFirstIgnoreCase(headers, HEADER_REMAINING, LEGACY_HEADER_REMAINING);
        String resetStr = findFirstIgnoreCase(headers, HEADER_RESET, LEGACY_HEADER_RESET);
        String policyStr = findHeaderIgnoreCase(headers, HEADER_POLICY);

        if (limitStr == null || remainingStr == null || resetStr == null) {
            throw new IllegalArgumentException(
                    "Missing required RateLimit headers (Limit, Remaining, Reset)");
        }

        long parsedLimit = parseQuotaLimit(limitStr);
        long parsedRemaining = parseNonNegativeLong(remainingStr, "Remaining");
        long parsedReset = parseNonNegativeLong(resetStr, "Reset");
        List<RateLimitPolicy> parsedPolicies = (policyStr != null && !policyStr.isBlank())
                ? RateLimitPolicy.parseAll(policyStr)
                : List.of();

        return new RateLimitHeaders(parsedLimit, parsedRemaining, parsedReset, parsedPolicies);
    }

    /** Parses strictly standard IETF {@code RateLimit-*} headers. */
    public static RateLimitHeaders parseIetf(Map<String, String> headers) {
        Objects.requireNonNull(headers, "headers");
        String limitStr = findHeaderIgnoreCase(headers, HEADER_LIMIT);
        String remainingStr = findHeaderIgnoreCase(headers, HEADER_REMAINING);
        String resetStr = findHeaderIgnoreCase(headers, HEADER_RESET);
        String policyStr = findHeaderIgnoreCase(headers, HEADER_POLICY);

        if (limitStr == null || remainingStr == null || resetStr == null) {
            throw new IllegalArgumentException("Missing required IETF RateLimit-* headers");
        }
        List<RateLimitPolicy> parsedPolicies = (policyStr != null && !policyStr.isBlank())
                ? RateLimitPolicy.parseAll(policyStr)
                : List.of();
        return new RateLimitHeaders(
                parseQuotaLimit(limitStr),
                parseNonNegativeLong(remainingStr, HEADER_REMAINING),
                parseNonNegativeLong(resetStr, HEADER_RESET),
                parsedPolicies
        );
    }

    /** Parses strictly legacy {@code X-RateLimit-*} headers. */
    public static RateLimitHeaders parseLegacy(Map<String, String> headers) {
        Objects.requireNonNull(headers, "headers");
        String limitStr = findHeaderIgnoreCase(headers, LEGACY_HEADER_LIMIT);
        String remainingStr = findHeaderIgnoreCase(headers, LEGACY_HEADER_REMAINING);
        String resetStr = findHeaderIgnoreCase(headers, LEGACY_HEADER_RESET);

        if (limitStr == null || remainingStr == null || resetStr == null) {
            throw new IllegalArgumentException("Missing required legacy X-RateLimit-* headers");
        }
        return new RateLimitHeaders(
                parseNonNegativeLong(limitStr, LEGACY_HEADER_LIMIT),
                parseNonNegativeLong(remainingStr, LEGACY_HEADER_REMAINING),
                parseNonNegativeLong(resetStr, LEGACY_HEADER_RESET),
                List.of()
        );
    }

    public long limit() {
        return limit;
    }

    public long remaining() {
        return remaining;
    }

    public long resetSeconds() {
        return resetSeconds;
    }

    public List<RateLimitPolicy> policies() {
        return policies;
    }

    /** Returns {@code true} when remaining quota is zero. */
    public boolean isExhausted() {
        return remaining == 0;
    }

    /** Returns quota utilization in {@code [0.0, 1.0]}. */
    public double usageRatio() {
        if (limit == 0) {
            return 1.0;
        }
        long used = limit - Math.min(limit, remaining);
        return (double) used / (double) limit;
    }

    /** Builds standard IETF {@code RateLimit-*} response headers. */
    public Map<String, String> toIetfHeaders() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put(HEADER_LIMIT, Long.toString(limit));
        map.put(HEADER_REMAINING, Long.toString(remaining));
        map.put(HEADER_RESET, Long.toString(resetSeconds));
        if (!policies.isEmpty()) {
            map.put(HEADER_POLICY, RateLimitPolicy.formatAll(policies));
        }
        return Map.copyOf(map);
    }

    /** Builds legacy {@code X-RateLimit-*} response headers with delta-seconds reset. */
    public Map<String, String> toLegacyHeaders() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put(LEGACY_HEADER_LIMIT, Long.toString(limit));
        map.put(LEGACY_HEADER_REMAINING, Long.toString(remaining));
        map.put(LEGACY_HEADER_RESET, Long.toString(resetSeconds));
        return Map.copyOf(map);
    }

    /** Builds legacy {@code X-RateLimit-*} headers with {@code X-RateLimit-Reset} as Unix epoch seconds. */
    public Map<String, String> toLegacyHeadersWithEpochReset(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        long epochReset = clock.instant().getEpochSecond() + resetSeconds;
        Map<String, String> map = new LinkedHashMap<>();
        map.put(LEGACY_HEADER_LIMIT, Long.toString(limit));
        map.put(LEGACY_HEADER_REMAINING, Long.toString(remaining));
        map.put(LEGACY_HEADER_RESET, Long.toString(epochReset));
        return Map.copyOf(map);
    }

    /** Builds both IETF {@code RateLimit-*} and legacy {@code X-RateLimit-*} headers for dual-stack migration. */
    public Map<String, String> toAllHeaders() {
        Map<String, String> combined = new LinkedHashMap<>(toIetfHeaders());
        combined.putAll(toLegacyHeaders());
        return Map.copyOf(combined);
    }

    private static long parseQuotaLimit(String raw) {
        // IETF RateLimit-Limit may optionally carry quota-policy suffix like "100, 100;w=60"
        String firstToken = raw.split(",")[0].trim();
        return parseNonNegativeLong(firstToken, HEADER_LIMIT);
    }

    private static long parseNonNegativeLong(String raw, String name) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        if (raw.indexOf('\r') >= 0 || raw.indexOf('\n') >= 0) {
            throw new IllegalArgumentException(name + " must not contain CR/LF");
        }
        try {
            long val = Long.parseLong(raw.trim());
            if (val < 0) {
                throw new IllegalArgumentException(name + " must be >= 0, got: " + val);
            }
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for " + name + ": " + raw, e);
        }
    }

    private static String findFirstIgnoreCase(Map<String, String> headers, String primary, String fallback) {
        String v = findHeaderIgnoreCase(headers, primary);
        return v != null ? v : findHeaderIgnoreCase(headers, fallback);
    }

    private static String findHeaderIgnoreCase(Map<String, String> headers, String name) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RateLimitHeaders that)) return false;
        return limit == that.limit
                && remaining == that.remaining
                && resetSeconds == that.resetSeconds
                && policies.equals(that.policies);
    }

    @Override
    public int hashCode() {
        return Objects.hash(limit, remaining, resetSeconds, policies);
    }

    @Override
    public String toString() {
        return "RateLimitHeaders{limit=" + limit + ", remaining=" + remaining
                + ", resetSeconds=" + resetSeconds + ", policies=" + policies + '}';
    }

    public static final class Builder {
        private long limit;
        private long remaining;
        private long resetSeconds;
        private final List<RateLimitPolicy> policies = new ArrayList<>();

        private Builder() {
        }

        public Builder limit(long limit) {
            this.limit = limit;
            return this;
        }

        public Builder remaining(long remaining) {
            this.remaining = remaining;
            return this;
        }

        public Builder resetSeconds(long resetSeconds) {
            this.resetSeconds = resetSeconds;
            return this;
        }

        public Builder addPolicy(long quota, long windowSeconds) {
            this.policies.add(RateLimitPolicy.of(quota, windowSeconds));
            return this;
        }

        public Builder addNamedPolicy(String name, long quota, long windowSeconds) {
            this.policies.add(RateLimitPolicy.named(name, quota, windowSeconds));
            return this;
        }

        public Builder addPolicy(RateLimitPolicy policy) {
            this.policies.add(Objects.requireNonNull(policy, "policy"));
            return this;
        }

        public RateLimitHeaders build() {
            return new RateLimitHeaders(limit, remaining, resetSeconds, policies);
        }
    }
}
