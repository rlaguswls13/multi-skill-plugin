package com.msp.http.webhookreplay;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe webhook replay protection guard combining a configurable timestamp tolerance window
 * (default {@code ±5m}) with a bounded TTL delivery-ID/nonce cache.
 */
public final class WebhookReplayWindowGuard {

    public static final Duration DEFAULT_TOLERANCE = Duration.ofMinutes(5);
    public static final int DEFAULT_MAX_ENTRIES = 10_000;

    private final Duration tolerance;
    private final Duration cacheTtl;
    private final int maxEntries;
    private final Clock clock;
    private final LinkedHashMap<String, Instant> seenDeliveries = new LinkedHashMap<>();

    /** Creates a guard with {@code ±5m} tolerance, 10-minute cache TTL, 10,000 max entries, and system UTC clock. */
    public WebhookReplayWindowGuard() {
        this(DEFAULT_TOLERANCE, DEFAULT_TOLERANCE.multipliedBy(2), DEFAULT_MAX_ENTRIES, Clock.systemUTC());
    }

    /** Creates a guard with custom tolerance and clock (cache TTL defaults to {@code 2 * tolerance}). */
    public WebhookReplayWindowGuard(Duration tolerance, Clock clock) {
        this(tolerance, Objects.requireNonNull(tolerance, "tolerance").multipliedBy(2), DEFAULT_MAX_ENTRIES, clock);
    }

    /** Creates a fully configured replay guard. */
    public WebhookReplayWindowGuard(Duration tolerance, Duration cacheTtl, int maxEntries, Clock clock) {
        Objects.requireNonNull(tolerance, "tolerance");
        Objects.requireNonNull(cacheTtl, "cacheTtl");
        Objects.requireNonNull(clock, "clock");
        if (tolerance.isNegative()) {
            throw new IllegalArgumentException("tolerance must not be negative: " + tolerance);
        }
        if (cacheTtl.isNegative() || cacheTtl.isZero()) {
            throw new IllegalArgumentException("cacheTtl must be positive: " + cacheTtl);
        }
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be > 0, got: " + maxEntries);
        }
        this.tolerance = tolerance;
        this.cacheTtl = cacheTtl;
        this.maxEntries = maxEntries;
        this.clock = clock;
    }

    /**
     * Atomically verifies that {@code timestamp} is within the configured {@code ±tolerance} window
     * and {@code deliveryId} has not been recorded within {@code cacheTtl}, recording it on success.
     */
    public boolean isFreshAndRecord(String deliveryId, Instant timestamp) {
        return checkAndRecord(deliveryId, timestamp).accepted();
    }

    /** Convenience overload accepting Unix epoch seconds. */
    public boolean isFreshAndRecord(String deliveryId, long timestampEpochSeconds) {
        return checkAndRecord(deliveryId, Instant.ofEpochSecond(timestampEpochSeconds)).accepted();
    }

    /** Convenience overload accepting Unix epoch seconds and returning detailed status. */
    public ReplayCheckResult checkAndRecord(String deliveryId, long timestampEpochSeconds) {
        return checkAndRecord(deliveryId, Instant.ofEpochSecond(timestampEpochSeconds));
    }

    /**
     * Atomically verifies timestamp freshness and delivery-ID uniqueness, recording accepted IDs.
     */
    public synchronized ReplayCheckResult checkAndRecord(String deliveryId, Instant timestamp) {
        if (deliveryId == null || deliveryId.isBlank()) {
            return ReplayCheckResult.rejected(
                    ReplayCheckStatus.REJECTED_INVALID_INPUT,
                    deliveryId,
                    0L,
                    "Delivery ID must not be null or blank"
            );
        }
        if (timestamp == null) {
            return ReplayCheckResult.rejected(
                    ReplayCheckStatus.REJECTED_INVALID_INPUT,
                    deliveryId,
                    0L,
                    "Timestamp must not be null"
            );
        }

        String normalizedId = deliveryId.trim();
        Instant now = clock.instant();
        Duration delta = Duration.between(timestamp, now); // positive => timestamp in past, negative => future
        long skewSeconds = delta.toSeconds();

        if (delta.compareTo(tolerance) > 0) {
            return ReplayCheckResult.rejected(
                    ReplayCheckStatus.REJECTED_TIMESTAMP_TOO_OLD,
                    normalizedId,
                    skewSeconds,
                    "Timestamp is older than allowed tolerance of " + tolerance.toSeconds() + "s"
            );
        }
        if (delta.negated().compareTo(tolerance) > 0) {
            return ReplayCheckResult.rejected(
                    ReplayCheckStatus.REJECTED_TIMESTAMP_IN_FUTURE,
                    normalizedId,
                    skewSeconds,
                    "Timestamp is further in the future than allowed tolerance of " + tolerance.toSeconds() + "s"
            );
        }

        purgeExpiredLocked(now);

        Instant existingExpiry = seenDeliveries.get(normalizedId);
        if (existingExpiry != null && existingExpiry.isAfter(now)) {
            return ReplayCheckResult.rejected(
                    ReplayCheckStatus.REJECTED_REPLAY_DUPLICATE,
                    normalizedId,
                    skewSeconds,
                    "Duplicate delivery ID detected within replay cache TTL"
            );
        }

        // Enforce bounded capacity before inserting
        while (seenDeliveries.size() >= maxEntries) {
            Iterator<String> oldestIt = seenDeliveries.keySet().iterator();
            if (oldestIt.hasNext()) {
                oldestIt.next();
                oldestIt.remove();
            } else {
                break;
            }
        }

        seenDeliveries.put(normalizedId, now.plus(cacheTtl));
        return ReplayCheckResult.accepted(normalizedId, skewSeconds);
    }

    /** Checks whether {@code timestamp} falls within {@code [now - tolerance, now + tolerance]} without recording. */
    public boolean isTimestampWithinWindow(Instant timestamp) {
        if (timestamp == null) {
            return false;
        }
        Duration delta = Duration.between(timestamp, clock.instant());
        return delta.compareTo(tolerance) <= 0 && delta.negated().compareTo(tolerance) <= 0;
    }

    /** Purges expired delivery IDs and returns the number of entries removed. */
    public synchronized int purgeExpired() {
        return purgeExpiredLocked(clock.instant());
    }

    /** Returns the number of currently active (non-expired) cached delivery IDs. */
    public synchronized int activeCacheSize() {
        purgeExpiredLocked(clock.instant());
        return seenDeliveries.size();
    }

    /** Clears all recorded delivery IDs. */
    public synchronized void clear() {
        seenDeliveries.clear();
    }

    public Duration tolerance() {
        return tolerance;
    }

    public Duration cacheTtl() {
        return cacheTtl;
    }

    public int maxEntries() {
        return maxEntries;
    }

    private int purgeExpiredLocked(Instant now) {
        int removed = 0;
        Iterator<Map.Entry<String, Instant>> it = seenDeliveries.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Instant> entry = it.next();
            if (!entry.getValue().isAfter(now)) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }
}
