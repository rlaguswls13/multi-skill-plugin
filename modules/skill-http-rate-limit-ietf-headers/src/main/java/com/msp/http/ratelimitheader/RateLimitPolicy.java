package com.msp.http.ratelimitheader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Single quota policy item for the IETF {@code RateLimit-Policy} header.
 *
 * <p>Supports both classic draft syntax ({@code 100;w=60}) and named structured-field syntax
 * ({@code "burst";q=100;w=60}).</p>
 */
public record RateLimitPolicy(
        long quota,
        long windowSeconds,
        Optional<String> name,
        Map<String, String> parameters
) {
    public RateLimitPolicy {
        if (quota < 0) {
            throw new IllegalArgumentException("quota must be >= 0, got: " + quota);
        }
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be > 0, got: " + windowSeconds);
        }
        Objects.requireNonNull(name, "name");
        if (name.isPresent() && (name.get().isBlank() || name.get().contains("\"")
                || name.get().contains("\r") || name.get().contains("\n"))) {
            throw new IllegalArgumentException("Invalid policy name: " + name.get());
        }
        parameters = parameters == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
    }

    /** Creates an unnamed quota policy ({@code <quota>;w=<windowSeconds>}). */
    public static RateLimitPolicy of(long quota, long windowSeconds) {
        return new RateLimitPolicy(quota, windowSeconds, Optional.empty(), Map.of());
    }

    /** Creates a named quota policy ({@code "<name>";q=<quota>;w=<windowSeconds>}). */
    public static RateLimitPolicy named(String name, long quota, long windowSeconds) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Policy name must not be blank");
        }
        return new RateLimitPolicy(quota, windowSeconds, Optional.of(name.trim()), Map.of());
    }

    /** Formats this policy item to IETF {@code RateLimit-Policy} wire format. */
    public String toHeaderValue() {
        StringBuilder sb = new StringBuilder();
        if (name.isPresent()) {
            sb.append('"').append(name.get()).append("\";q=").append(quota).append(";w=").append(windowSeconds);
        } else {
            sb.append(quota).append(";w=").append(windowSeconds);
        }
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            sb.append(';').append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.toString();
    }

    /** Formats a list of policies as a comma-separated {@code RateLimit-Policy} header value. */
    public static String formatAll(List<RateLimitPolicy> policies) {
        Objects.requireNonNull(policies, "policies");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < policies.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(policies.get(i).toHeaderValue());
        }
        return sb.toString();
    }

    /** Parses a comma-separated {@code RateLimit-Policy} header into an immutable list of policies. */
    public static List<RateLimitPolicy> parseAll(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new IllegalArgumentException("RateLimit-Policy header must not be null or blank");
        }
        if (headerValue.indexOf('\r') >= 0 || headerValue.indexOf('\n') >= 0) {
            throw new IllegalArgumentException("RateLimit-Policy header must not contain CR/LF");
        }
        String[] entries = headerValue.split(",");
        List<RateLimitPolicy> result = new ArrayList<>(entries.length);
        for (String rawEntry : entries) {
            String entry = rawEntry.trim();
            if (entry.isEmpty()) {
                throw new IllegalArgumentException("Empty entry in RateLimit-Policy: " + headerValue);
            }
            result.add(parseSingle(entry));
        }
        return List.copyOf(result);
    }

    private static RateLimitPolicy parseSingle(String entry) {
        String[] parts = entry.split(";");
        String first = parts[0].trim();

        String policyName = null;
        Long quota = null;
        Long window = null;
        Map<String, String> extraParams = new LinkedHashMap<>();

        if (first.startsWith("\"") && first.endsWith("\"") && first.length() >= 2) {
            policyName = first.substring(1, first.length() - 1).trim();
        } else {
            quota = parseNonNegativeLong(first, "quota");
        }

        for (int i = 1; i < parts.length; i++) {
            String param = parts[i].trim();
            if (param.isEmpty()) continue;
            int eq = param.indexOf('=');
            if (eq <= 0 || eq == param.length() - 1) {
                throw new IllegalArgumentException("Malformed RateLimit-Policy parameter: " + param);
            }
            String key = param.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String val = param.substring(eq + 1).trim();
            switch (key) {
                case "q" -> quota = parseNonNegativeLong(val, "q");
                case "w" -> window = parseNonNegativeLong(val, "w");
                default -> extraParams.put(key, val);
            }
        }

        if (quota == null) {
            throw new IllegalArgumentException("Missing quota in RateLimit-Policy: " + entry);
        }
        if (window == null || window <= 0) {
            throw new IllegalArgumentException("Missing or non-positive window (w) in RateLimit-Policy: " + entry);
        }
        return new RateLimitPolicy(quota, window, Optional.ofNullable(policyName), extraParams);
    }

    private static long parseNonNegativeLong(String raw, String field) {
        try {
            long v = Long.parseLong(raw);
            if (v < 0) {
                throw new IllegalArgumentException(field + " must be >= 0, got: " + raw);
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for " + field + ": " + raw, e);
        }
    }
}
