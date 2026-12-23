package com.msp.val.dupsubmit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 short-window duplicate form/payment submission blocker using payload SHA-256 hash.
 */
public final class DuplicateSubmissionGuard {

    private final Clock clock;
    private final Duration window;
    private final Map<String, Instant> seenUntil = new ConcurrentHashMap<>();

    public DuplicateSubmissionGuard(Clock clock, Duration window) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (window == null || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("window must be positive");
        }
        this.window = window;
    }

    /**
     * Returns true if submission is accepted (not a duplicate within window), false if blocked as duplicate.
     */
    public boolean tryAcquire(String actorId, String action, String payload) {
        Objects.requireNonNull(actorId, "actorId must not be null");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(payload, "payload must not be null");

        String key = sha256(actorId + "\0" + action + "\0" + payload);
        Instant now = clock.instant();
        Instant expiry = now.plus(window);
        final boolean[] acquired = {false};
        seenUntil.compute(key, (k, existingExpiry) -> {
            if (existingExpiry == null || !existingExpiry.isAfter(now)) {
                acquired[0] = true;
                return expiry;
            }
            return existingExpiry;
        });
        return acquired[0];
    }

    public int purgeExpired() {
        Instant now = clock.instant();
        int removed = 0;
        for (Map.Entry<String, Instant> e : seenUntil.entrySet()) {
            if (!e.getValue().isAfter(now) && seenUntil.remove(e.getKey(), e.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
