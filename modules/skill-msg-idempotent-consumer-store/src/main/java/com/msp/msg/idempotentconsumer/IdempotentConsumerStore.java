package com.msp.msg.idempotentconsumer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

/**
 * Thread-safe, TTL-backed idempotent message consumer store with injectable {@link Clock}
 * and duplicate suppression metrics.
 *
 * <p>Guarantees that for any active (non-expired) {@code messageId}, at most one caller executes
 * the handler. If the handler throws an exception, the reservation is rolled back so subsequent
 * retries can re-process the message.</p>
 */
public final class IdempotentConsumerStore {

    private static final class Entry {
        final Instant expiresAt;

        Entry(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }
    }

    private final Duration ttl;
    private final Clock clock;
    private final ConcurrentHashMap<String, Entry> store = new ConcurrentHashMap<>();
    private final LongAdder processedCount = new LongAdder();
    private final LongAdder duplicateCount = new LongAdder();
    private final LongAdder failedCount = new LongAdder();
    private final LongAdder expiredCount = new LongAdder();

    public IdempotentConsumerStore(Duration ttl) {
        this(ttl, Clock.systemUTC());
    }

    public IdempotentConsumerStore(Duration ttl, Clock clock) {
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("TTL must be a positive duration");
        }
        this.ttl = ttl;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Atomically checks and claims {@code messageId}; if not already processed (or if expired),
     * executes {@code action} and returns {@code true}. Otherwise increments duplicate count
     * and returns {@code false}.
     */
    public boolean tryProcess(String messageId, Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        ProcessOutcome<Void> outcome = tryCompute(messageId, () -> {
            action.run();
            return null;
        });
        return outcome.executed();
    }

    /**
     * Atomically checks and claims {@code messageId}; if not already processed (or if expired),
     * executes {@code action} and returns {@link ProcessOutcome#executed(Object)}.
     * Otherwise increments duplicate count and returns {@link ProcessOutcome#duplicateOutcome()}.
     */
    public <T> ProcessOutcome<T> tryCompute(String messageId, Supplier<T> action) {
        validateMessageId(messageId);
        Objects.requireNonNull(action, "action must not be null");

        Instant now = clock.instant();
        Entry newEntry = new Entry(now.plus(ttl));
        AtomicBoolean claimed = new AtomicBoolean(false);

        store.compute(messageId, (key, existing) -> {
            if (existing == null) {
                claimed.set(true);
                return newEntry;
            }
            if (!now.isBefore(existing.expiresAt)) {
                expiredCount.increment();
                claimed.set(true);
                return newEntry;
            }
            return existing;
        });

        if (!claimed.get()) {
            duplicateCount.increment();
            return ProcessOutcome.duplicateOutcome();
        }

        try {
            T result = action.get();
            processedCount.increment();
            return ProcessOutcome.executed(result);
        } catch (RuntimeException | Error e) {
            store.remove(messageId, newEntry);
            failedCount.increment();
            throw e;
        }
    }

    /**
     * Returns {@code true} if {@code messageId} is currently recorded and has not expired.
     */
    public boolean isProcessed(String messageId) {
        validateMessageId(messageId);
        Entry existing = store.get(messageId);
        if (existing == null) {
            return false;
        }
        if (!clock.instant().isBefore(existing.expiresAt)) {
            if (store.remove(messageId, existing)) {
                expiredCount.increment();
            }
            return false;
        }
        return true;
    }

    /**
     * Evicts all currently expired entries from memory and returns the number of evicted keys.
     */
    public int evictExpired() {
        Instant now = clock.instant();
        int evicted = 0;
        Iterator<Map.Entry<String, Entry>> it = store.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Entry> e = it.next();
            if (!now.isBefore(e.getValue().expiresAt)) {
                if (store.remove(e.getKey(), e.getValue())) {
                    expiredCount.increment();
                    evicted++;
                }
            }
        }
        return evicted;
    }

    public IdempotencyMetrics metrics() {
        return new IdempotencyMetrics(
                processedCount.sum(),
                duplicateCount.sum(),
                failedCount.sum(),
                expiredCount.sum(),
                store.size()
        );
    }

    private static void validateMessageId(String messageId) {
        if (messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException("messageId must not be null or blank");
        }
    }
}
