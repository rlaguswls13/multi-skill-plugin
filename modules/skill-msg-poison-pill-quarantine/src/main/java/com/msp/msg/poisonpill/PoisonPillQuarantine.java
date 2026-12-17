package com.msp.msg.poisonpill;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java Poison-Pill Quarantine manager.
 * Counts repeated processing failures per message ID and automatically quarantines
 * messages that reach {@code maxFailuresBeforeQuarantine}.
 */
public final class PoisonPillQuarantine<T> {

    public record QuarantinedItem<T>(String messageId, T payload, int failureCount, String lastError, Instant quarantinedAt) {}

    private final int maxFailures;
    private final Clock clock;
    private final Map<String, Integer> failureCounts = new LinkedHashMap<>();
    private final Map<String, QuarantinedItem<T>> vault = new LinkedHashMap<>();

    public PoisonPillQuarantine(int maxFailures, Clock clock) {
        if (maxFailures <= 0) throw new IllegalArgumentException("maxFailures must be > 0");
        this.maxFailures = maxFailures;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public PoisonPillQuarantine(int maxFailures) {
        this(maxFailures, Clock.systemUTC());
    }

    public synchronized boolean isQuarantined(String messageId) {
        return vault.containsKey(messageId);
    }

    /**
     * Records a processing failure. Returns {@code true} if the message is now quarantined.
     */
    public synchronized boolean recordFailure(String messageId, T payload, String errorMessage) {
        if (messageId == null || messageId.isBlank()) throw new IllegalArgumentException("messageId blank");
        int count = failureCounts.merge(messageId, 1, Integer::sum);
        if (count >= maxFailures) {
            vault.put(messageId, new QuarantinedItem<>(messageId, payload, count, errorMessage, clock.instant()));
            return true;
        }
        return false;
    }

    public synchronized void recordSuccess(String messageId) {
        failureCounts.remove(messageId);
    }

    public synchronized Optional<QuarantinedItem<T>> release(String messageId) {
        failureCounts.remove(messageId);
        return Optional.ofNullable(vault.remove(messageId));
    }

    public synchronized List<QuarantinedItem<T>> listQuarantined() {
        return List.copyOf(vault.values());
    }
}
