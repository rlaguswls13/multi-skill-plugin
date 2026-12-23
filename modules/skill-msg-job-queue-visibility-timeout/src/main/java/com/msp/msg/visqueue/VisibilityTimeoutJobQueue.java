package com.msp.msg.visqueue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * SQS-style in-memory job queue with visibility timeout, receipt handles, ack/nack, and dead-letter escalation.
 */
public final class VisibilityTimeoutJobQueue<T> {

    public record Delivery<T>(String receiptHandle, String jobId, T payload, int receiveCount, Instant visibleAgainAt) {
    }

    private static final class Entry<T> {
        final String jobId;
        final T payload;
        int receiveCount;
        String activeReceipt;
        Instant visibleAt;

        Entry(String jobId, T payload, Instant visibleAt) {
            this.jobId = jobId;
            this.payload = payload;
            this.visibleAt = visibleAt;
        }
    }

    private final Clock clock;
    private final Duration visibilityTimeout;
    private final int maxReceiveCount;
    private final Deque<Entry<T>> pending = new ArrayDeque<>();
    private final Map<String, Entry<T>> inFlight = new HashMap<>();
    private final Deque<T> deadLetters = new ArrayDeque<>();

    public VisibilityTimeoutJobQueue(Clock clock, Duration visibilityTimeout, int maxReceiveCount) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.visibilityTimeout = Objects.requireNonNull(visibilityTimeout, "visibilityTimeout must not be null");
        if (maxReceiveCount < 1) {
            throw new IllegalArgumentException("maxReceiveCount must be >= 1");
        }
        this.maxReceiveCount = maxReceiveCount;
    }

    public synchronized String enqueue(String jobId, T payload) {
        Objects.requireNonNull(jobId, "jobId must not be null");
        pending.addLast(new Entry<>(jobId, payload, clock.instant()));
        return jobId;
    }

    public synchronized Optional<Delivery<T>> poll() {
        requeueExpired();
        Instant now = clock.instant();
        while (!pending.isEmpty()) {
            Entry<T> entry = pending.pollFirst();
            entry.receiveCount++;
            if (entry.receiveCount > maxReceiveCount) {
                deadLetters.addLast(entry.payload);
                continue;
            }
            entry.activeReceipt = UUID.randomUUID().toString();
            entry.visibleAt = now.plus(visibilityTimeout);
            inFlight.put(entry.activeReceipt, entry);
            return Optional.of(new Delivery<>(entry.activeReceipt, entry.jobId, entry.payload,
                    entry.receiveCount, entry.visibleAt));
        }
        return Optional.empty();
    }

    public synchronized boolean acknowledge(String receiptHandle) {
        return inFlight.remove(receiptHandle) != null;
    }

    public synchronized boolean nack(String receiptHandle) {
        Entry<T> e = inFlight.remove(receiptHandle);
        if (e == null) return false;
        e.activeReceipt = null;
        e.visibleAt = clock.instant();
        pending.addFirst(e);
        return true;
    }

    public synchronized int deadLetterCount() {
        requeueExpired();
        return deadLetters.size();
    }

    private void requeueExpired() {
        Instant now = clock.instant();
        Iterator<Map.Entry<String, Entry<T>>> it = inFlight.entrySet().iterator();
        while (it.hasNext()) {
            Entry<T> e = it.next().getValue();
            if (!e.visibleAt.isAfter(now)) {
                it.remove();
                e.activeReceipt = null;
                pending.addLast(e);
            }
        }
    }
}
