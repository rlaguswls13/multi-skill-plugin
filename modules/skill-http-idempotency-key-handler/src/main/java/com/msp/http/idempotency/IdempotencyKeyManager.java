package com.msp.http.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe IETF Idempotency-Key state manager supporting:
 * <ul>
 *     <li>{@code IN_PROGRESS} lock acquisition and HTTP 409 Conflict detection</li>
 *     <li>{@code COMPLETED} cached response replay</li>
 *     <li>Request payload fingerprint mismatch detection (HTTP 422 Unprocessable Content)</li>
 *     <li>TTL-based automatic expiration and manual cleanup</li>
 * </ul>
 */
public final class IdempotencyKeyManager {

    private static final HexFormat HEX = HexFormat.of();

    private final ConcurrentHashMap<String, IdempotencyRecord> store = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;

    public IdempotencyKeyManager(Duration ttl) {
        this(ttl, Clock.systemUTC());
    }

    public IdempotencyKeyManager(Duration ttl, Clock clock) {
        Objects.requireNonNull(ttl, "ttl");
        Objects.requireNonNull(clock, "clock");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive, got: " + ttl);
        }
        this.ttl = ttl;
        this.clock = clock;
    }

    /**
     * Computes a deterministic SHA-256 hex fingerprint for an HTTP request.
     */
    public static String computeFingerprint(String method, String path, String body) {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(path, "path");
        String safeBody = body == null ? "" : body;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(method.trim().toUpperCase().getBytes(StandardCharsets.UTF_8));
            md.update((byte) '\n');
            md.update(path.trim().getBytes(StandardCharsets.UTF_8));
            md.update((byte) '\n');
            md.update(safeBody.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * Atomically evaluates and acquires an idempotency key for the given request fingerprint.
     */
    public IdempotencyDecision acquire(String key, String requestFingerprint) {
        validateKey(key);
        if (requestFingerprint == null || requestFingerprint.isBlank()) {
            throw new IllegalArgumentException("requestFingerprint must not be blank");
        }
        Instant now = clock.instant();
        AtomicReference<IdempotencyDecision> decisionRef = new AtomicReference<>();

        store.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now) || existing.status() == IdempotencyStatus.FAILED) {
                decisionRef.set(IdempotencyDecision.proceed());
                return new IdempotencyRecord(
                        k,
                        requestFingerprint,
                        IdempotencyStatus.IN_PROGRESS,
                        null,
                        now,
                        now.plus(ttl)
                );
            }
            if (!existing.requestFingerprint().equals(requestFingerprint)) {
                decisionRef.set(IdempotencyDecision.fingerprintMismatch());
                return existing;
            }
            if (existing.status() == IdempotencyStatus.IN_PROGRESS) {
                decisionRef.set(IdempotencyDecision.conflictInProgress());
                return existing;
            }
            decisionRef.set(IdempotencyDecision.replay(existing.response()));
            return existing;
        });

        return decisionRef.get();
    }

    /**
     * Marks an {@code IN_PROGRESS} key as {@code COMPLETED} and stores the response for future replays.
     */
    public void complete(String key, CachedHttpResponse response) {
        validateKey(key);
        Objects.requireNonNull(response, "response");
        Instant now = clock.instant();
        store.compute(key, (k, existing) -> {
            if (existing == null) {
                throw new IllegalStateException("No active idempotency record found for key: " + key);
            }
            return new IdempotencyRecord(
                    k,
                    existing.requestFingerprint(),
                    IdempotencyStatus.COMPLETED,
                    response,
                    existing.createdAt(),
                    now.plus(ttl)
            );
        });
    }

    /**
     * Marks a key as {@code FAILED} so the client may safely retry the same Idempotency-Key.
     */
    public void markFailed(String key) {
        validateKey(key);
        store.computeIfPresent(key, (k, existing) -> new IdempotencyRecord(
                k,
                existing.requestFingerprint(),
                IdempotencyStatus.FAILED,
                null,
                existing.createdAt(),
                existing.expiresAt()
        ));
    }

    /**
     * Removes a key from the store completely.
     */
    public void release(String key) {
        validateKey(key);
        store.remove(key);
    }

    /**
     * Inspects a non-expired record if present.
     */
    public Optional<IdempotencyRecord> inspect(String key) {
        validateKey(key);
        IdempotencyRecord record = store.get(key);
        if (record == null || record.isExpired(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(record);
    }

    /**
     * Removes all expired records and returns the count of purged entries.
     */
    public int purgeExpired() {
        Instant now = clock.instant();
        int[] removed = {0};
        store.entrySet().removeIf(entry -> {
            if (entry.getValue().isExpired(now)) {
                removed[0]++;
                return true;
            }
            return false;
        });
        return removed[0];
    }

    public int activeCount() {
        Instant now = clock.instant();
        return (int) store.values().stream().filter(r -> !r.isExpired(now)).count();
    }

    private static void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key must not be blank");
        }
    }
}
