package com.msp.sql.outbox;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Transactional Outbox pattern record store &amp; batch dispatcher with retry/dead-letter transitions (Pure Java 21).
 */
public final class OutboxDispatcher {

    public enum Status {
        PENDING, PUBLISHED, FAILED, DEAD_LETTER
    }

    public record OutboxRecord(String id, String aggregateType, String aggregateId, String eventType,
                               String payload, Status status, int attempts, Instant createdAt,
                               Instant publishedAt, String lastError) {
    }

    public record DispatchSummary(int processed, int published, int failed, int deadLettered) {
    }

    private final Map<String, OutboxRecord> store = new LinkedHashMap<>();
    private final int maxAttempts;
    private final Clock clock;

    public OutboxDispatcher(int maxAttempts, Clock clock) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        this.maxAttempts = maxAttempts;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized OutboxRecord enqueue(String id, String aggregateType, String aggregateId,
                                             String eventType, String payload) {
        Objects.requireNonNull(id, "id");
        OutboxRecord rec = new OutboxRecord(id, aggregateType, aggregateId, eventType, payload,
                Status.PENDING, 0, clock.instant(), null, null);
        store.put(id, rec);
        return rec;
    }

    public synchronized DispatchSummary dispatchBatch(int batchSize, Consumer<OutboxRecord> publisher) {
        Objects.requireNonNull(publisher, "publisher");
        int processed = 0, published = 0, failed = 0, dead = 0;

        List<OutboxRecord> candidates = new ArrayList<>();
        for (OutboxRecord rec : store.values()) {
            if (rec.status() == Status.PENDING || rec.status() == Status.FAILED) {
                candidates.add(rec);
                if (candidates.size() >= batchSize) break;
            }
        }

        for (OutboxRecord rec : candidates) {
            processed++;
            int nextAttempts = rec.attempts() + 1;
            try {
                publisher.accept(rec);
                store.put(rec.id(), new OutboxRecord(rec.id(), rec.aggregateType(), rec.aggregateId(),
                        rec.eventType(), rec.payload(), Status.PUBLISHED, nextAttempts,
                        rec.createdAt(), clock.instant(), null));
                published++;
            } catch (RuntimeException ex) {
                Status nextStatus = nextAttempts >= maxAttempts ? Status.DEAD_LETTER : Status.FAILED;
                store.put(rec.id(), new OutboxRecord(rec.id(), rec.aggregateType(), rec.aggregateId(),
                        rec.eventType(), rec.payload(), nextStatus, nextAttempts,
                        rec.createdAt(), null, ex.getMessage()));
                if (nextStatus == Status.DEAD_LETTER) dead++;
                else failed++;
            }
        }
        return new DispatchSummary(processed, published, failed, dead);
    }

    public synchronized OutboxRecord find(String id) {
        return store.get(id);
    }

    public synchronized List<OutboxRecord> byStatus(Status status) {
        return store.values().stream().filter(r -> r.status() == status).toList();
    }
}
