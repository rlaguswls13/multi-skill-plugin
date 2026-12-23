package com.msp.msg.cmddedup;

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
import java.util.function.Supplier;

/**
 * Pure Java 21 command payload hash deduplicator returning cached results within TTL.
 */
public final class CommandIdempotencyDedup<R> {

    public record ExecutionResult<R>(R result, boolean deduplicated, String payloadHash) {
    }

    private record Cached<R>(R value, Instant expiresAt) {
    }

    private final Clock clock;
    private final Duration ttl;
    private final Map<String, Cached<R>> store = new ConcurrentHashMap<>();

    public CommandIdempotencyDedup(Clock clock, Duration ttl) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        this.ttl = ttl;
    }

    public ExecutionResult<R> executeOnce(String commandName, String payload, Supplier<R> action) {
        Objects.requireNonNull(commandName, "commandName must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        Objects.requireNonNull(action, "action must not be null");

        String hash = sha256Hex(commandName + "\0" + payload);
        Instant now = clock.instant();
        Cached<R> existing = store.get(hash);
        if (existing != null && existing.expiresAt().isAfter(now)) {
            return new ExecutionResult<>(existing.value(), true, hash);
        }
        R computed = action.get();
        store.put(hash, new Cached<>(computed, now.plus(ttl)));
        return new ExecutionResult<>(computed, false, hash);
    }

    public int purgeExpired() {
        Instant now = clock.instant();
        int removed = 0;
        for (Map.Entry<String, Cached<R>> e : store.entrySet()) {
            if (!e.getValue().expiresAt().isAfter(now) && store.remove(e.getKey(), e.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
