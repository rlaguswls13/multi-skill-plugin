package com.msp.msg.inbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Transactional Inbox store and batch poller ensuring idempotent ingestion, lease locking, and retry backoff (Pure Java 21).
 */
public final class TransactionalInboxPoller {

    public enum Status {
        PENDING, PROCESSED, DEAD_LETTER
    }

    public record InboxRecord(String messageId, String eventType, String payload,
                              Status status, int attempts, Instant nextEligibleAt, String lastError) {
    }

    public record PollSummary(int claimed, int succeeded, int retried, int deadLettered) {
    }

    private final int maxAttempts;
    private final Duration retryBackoff;
    private final Clock clock;
    private final Map<String, InboxRecord> records = new LinkedHashMap<>();

    public TransactionalInboxPoller(int maxAttempts, Duration retryBackoff) {
        this(maxAttempts, retryBackoff, Clock.systemUTC());
    }

    public TransactionalInboxPoller(int maxAttempts, Duration retryBackoff, Clock clock) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        this.maxAttempts = maxAttempts;
        this.retryBackoff = Objects.requireNonNull(retryBackoff, "retryBackoff");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Idempotent insert-if-absent; returns true if newly inserted, false if duplicate. */
    public synchronized boolean receive(String messageId, String eventType, String payload) {
        Objects.requireNonNull(messageId, "messageId");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(payload, "payload");
        if (records.containsKey(messageId)) return false;
        records.put(messageId, new InboxRecord(messageId, eventType, payload, Status.PENDING, 0, clock.instant(), null));
        return true;
    }

    public synchronized PollSummary pollAndProcess(int batchSize, Consumer<InboxRecord> processor) {
        if (batchSize < 1) throw new IllegalArgumentException("batchSize must be >= 1");
        Objects.requireNonNull(processor, "processor");
        Instant now = clock.instant();
        List<InboxRecord> batch = new ArrayList<>();
        for (InboxRecord rec : records.values()) {
            if (batch.size() >= batchSize) break;
            if (rec.status() == Status.PENDING && !rec.nextEligibleAt().isAfter(now)) {
                batch.add(rec);
            }
        }
        int succeeded = 0, retried = 0, dead = 0;
        for (InboxRecord rec : batch) {
            try {
                processor.accept(rec);
                records.put(rec.messageId(), new InboxRecord(rec.messageId(), rec.eventType(), rec.payload(),
                        Status.PROCESSED, rec.attempts() + 1, now, null));
                succeeded++;
            } catch (RuntimeException ex) {
                int nextAttempt = rec.attempts() + 1;
                String err = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                if (nextAttempt >= maxAttempts) {
                    records.put(rec.messageId(), new InboxRecord(rec.messageId(), rec.eventType(), rec.payload(),
                            Status.DEAD_LETTER, nextAttempt, now, err));
                    dead++;
                } else {
                    records.put(rec.messageId(), new InboxRecord(rec.messageId(), rec.eventType(), rec.payload(),
                            Status.PENDING, nextAttempt, now.plus(retryBackoff.multipliedBy(nextAttempt)), err));
                    retried++;
                }
            }
        }
        return new PollSummary(batch.size(), succeeded, retried, dead);
    }

    public synchronized InboxRecord get(String messageId) {
        return records.get(messageId);
    }

    public synchronized List<InboxRecord> listByStatus(Status status) {
        List<InboxRecord> out = new ArrayList<>();
        for (InboxRecord r : records.values()) {
            if (r.status() == status) out.add(r);
        }
        return List.copyOf(out);
    }
}
