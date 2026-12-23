package com.msp.msg.retryhdr;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 message retry metadata header propagator (count, first failure timestamp, root error).
 */
public final class RetryHeaderPropagator {

    public static final String HEADER_RETRY_COUNT = "x-retry-count";
    public static final String HEADER_FIRST_FAILURE_AT = "x-first-failure-at";
    public static final String HEADER_LAST_FAILURE_AT = "x-last-failure-at";
    public static final String HEADER_ROOT_ERROR = "x-root-error";
    public static final String HEADER_ORIGINAL_TOPIC = "x-original-topic";

    private RetryHeaderPropagator() {
    }

    public static Map<String, String> recordFailure(
            Map<String, String> existingHeaders,
            String originalTopic,
            String errorMessage,
            Instant now) {
        Objects.requireNonNull(existingHeaders, "existingHeaders must not be null");
        Objects.requireNonNull(now, "now must not be null");

        Map<String, String> next = new LinkedHashMap<>(existingHeaders);
        int count = retryCount(existingHeaders) + 1;
        next.put(HEADER_RETRY_COUNT, Integer.toString(count));
        next.putIfAbsent(HEADER_FIRST_FAILURE_AT, now.toString());
        next.put(HEADER_LAST_FAILURE_AT, now.toString());
        if (originalTopic != null && !originalTopic.isBlank()) {
            next.putIfAbsent(HEADER_ORIGINAL_TOPIC, originalTopic);
        }
        if (errorMessage != null) {
            next.putIfAbsent(HEADER_ROOT_ERROR, errorMessage);
        }
        return Collections.unmodifiableMap(next);
    }

    public static int retryCount(Map<String, String> headers) {
        String raw = headers.get(HEADER_RETRY_COUNT);
        if (raw == null || raw.isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean isExhausted(Map<String, String> headers, int maxRetries) {
        return retryCount(headers) >= maxRetries;
    }
}
