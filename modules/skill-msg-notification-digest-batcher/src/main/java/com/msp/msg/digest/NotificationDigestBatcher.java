package com.msp.msg.digest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Batches multiple notifications per recipient within a digest window into a single digest summary.
 */
public final class NotificationDigestBatcher {

    public record Notification(String recipientId, String category, String message, Instant createdAt) {
    }

    public record DigestBatch(String recipientId, Instant windowStart, Instant flushedAt, List<Notification> items) {
    }

    private static final class Bucket {
        final Instant windowStart;
        final List<Notification> items = new ArrayList<>();

        Bucket(Instant windowStart) {
            this.windowStart = windowStart;
        }
    }

    private final Clock clock;
    private final Duration window;
    private final int maxBatchSize;
    private final Map<String, Bucket> pending = new LinkedHashMap<>();

    public NotificationDigestBatcher(Clock clock, Duration window, int maxBatchSize) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.window = Objects.requireNonNull(window, "window must not be null");
        if (maxBatchSize <= 0) throw new IllegalArgumentException("maxBatchSize must be > 0");
        this.maxBatchSize = maxBatchSize;
    }

    public synchronized DigestBatch submit(String recipientId, String category, String message) {
        Objects.requireNonNull(recipientId, "recipientId must not be null");
        Instant now = clock.instant();
        Bucket b = pending.computeIfAbsent(recipientId, k -> new Bucket(now));
        b.items.add(new Notification(recipientId, category, message, now));
        if (b.items.size() >= maxBatchSize) {
            pending.remove(recipientId);
            return new DigestBatch(recipientId, b.windowStart, now, List.copyOf(b.items));
        }
        return null;
    }

    public synchronized List<DigestBatch> flushDue() {
        Instant now = clock.instant();
        List<DigestBatch> ready = new ArrayList<>();
        var it = pending.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (!Duration.between(e.getValue().windowStart, now).minus(window).isNegative()) {
                ready.add(new DigestBatch(e.getKey(), e.getValue().windowStart, now, List.copyOf(e.getValue().items)));
                it.remove();
            }
        }
        return List.copyOf(ready);
    }

    public synchronized int pendingRecipientCount() {
        return pending.size();
    }
}
