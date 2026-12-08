package com.msp.http.idempotency;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable cached HTTP response stored for idempotent replay.
 */
public record CachedHttpResponse(
        int statusCode,
        Map<String, String> headers,
        String body
) {
    public CachedHttpResponse {
        if (statusCode < 100 || statusCode > 599) {
            throw new IllegalArgumentException("HTTP statusCode must be in [100, 599], got: " + statusCode);
        }
        headers = headers == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        body = body == null ? "" : body;
    }

    public static CachedHttpResponse of(int statusCode, String body) {
        return new CachedHttpResponse(statusCode, Map.of(), body);
    }
}
