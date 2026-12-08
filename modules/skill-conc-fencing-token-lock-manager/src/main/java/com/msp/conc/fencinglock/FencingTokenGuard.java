package com.msp.conc.fencinglock;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Resource-side stale fencing token guard.
 *
 * <p>Storage engines or downstream resources validate incoming write requests by calling
 * {@link #validateAndAdvance(String, long)}. Only tokens strictly greater than the highest
 * previously observed token for {@code key} are accepted.
 */
public final class FencingTokenGuard {

    private final ConcurrentHashMap<String, Long> highestTokens = new ConcurrentHashMap<>();

    /**
     * Atomically validates that {@code token} is strictly greater than the highest token seen for {@code key},
     * advancing the high-water mark if valid.
     *
     * @param key   resource identifier (non-null, non-blank)
     * @param token positive 64-bit fencing token
     * @return {@code true} if accepted and advanced, {@code false} if stale or duplicate
     */
    public boolean validateAndAdvance(String key, long token) {
        validateInputs(key, token);
        AtomicBoolean accepted = new AtomicBoolean(false);
        highestTokens.compute(key, (k, highest) -> {
            if (highest == null || token > highest) {
                accepted.set(true);
                return token;
            }
            return highest;
        });
        return accepted.get();
    }

    /**
     * Validates and advances the token, throwing {@link StaleFencingTokenException} if rejected.
     */
    public void requireValidAndAdvance(String key, long token) {
        validateInputs(key, token);
        AtomicLong rejectedHighest = new AtomicLong(-1L);
        highestTokens.compute(key, (k, highest) -> {
            if (highest == null || token > highest) {
                return token;
            }
            rejectedHighest.set(highest);
            return highest;
        });
        long seen = rejectedHighest.get();
        if (seen >= 0L) {
            throw new StaleFencingTokenException(key, token, seen);
        }
    }

    /**
     * Returns the highest token accepted so far for {@code key}, or {@code 0L} if none.
     */
    public long highestSeenToken(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
        return highestTokens.getOrDefault(key, 0L);
    }

    private static void validateInputs(String key, long token) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
        if (token <= 0L) {
            throw new IllegalArgumentException("token must be positive, got: " + token);
        }
    }
}
