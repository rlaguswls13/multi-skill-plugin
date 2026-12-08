package com.msp.http.varykey;

import java.util.Objects;
import java.util.Optional;

/**
 * Result of computing a canonical HTTP cache key incorporating {@code Vary} selected request headers.
 *
 * @param cacheable      {@code false} when {@code Vary: *} is present (response must not be cached)
 * @param canonicalInput normalized canonical text before SHA-256 hashing (empty when not cacheable)
 * @param sha256Hex      lowercase 64-character SHA-256 hex digest (empty when not cacheable)
 * @param vary           parsed {@link VaryHeader}
 */
public record CacheKeyResult(
        boolean cacheable,
        String canonicalInput,
        String sha256Hex,
        VaryHeader vary
) {

    public CacheKeyResult {
        Objects.requireNonNull(canonicalInput, "canonicalInput must not be null");
        Objects.requireNonNull(sha256Hex, "sha256Hex must not be null");
        Objects.requireNonNull(vary, "vary must not be null");
    }

    public static CacheKeyResult uncacheable(VaryHeader vary) {
        return new CacheKeyResult(false, "", "", vary);
    }

    public Optional<String> cacheKey() {
        return cacheable ? Optional.of(sha256Hex) : Optional.empty();
    }
}
