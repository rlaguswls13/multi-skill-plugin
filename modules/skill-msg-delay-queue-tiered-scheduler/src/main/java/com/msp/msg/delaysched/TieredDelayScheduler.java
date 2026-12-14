package com.msp.msg.delaysched;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Deterministic tiered delay message scheduler supporting fixed delay tiers (e.g. 5s, 30s, 5m)
 * or custom due instants, draining ready messages in chronological order.
 */
public final class TieredDelayScheduler<T> {

    public record ScheduledMessage<T>(String id, T payload, Instant dueAt, int tierLevel) {}

    private final List<Duration> tiers;
    private final PriorityQueue<ScheduledMessage<T>> queue =
            new PriorityQueue<>(Comparator.comparing(ScheduledMessage::dueAt));

    public TieredDelayScheduler(List<Duration> tiers) {
        Objects.requireNonNull(tiers, "tiers");
        if (tiers.isEmpty()) throw new IllegalArgumentException("At least one delay tier required");
        this.tiers = List.copyOf(tiers);
    }

    public synchronized ScheduledMessage<T> scheduleTier(String id, T payload, int tierLevel, Instant now) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(now, "now");
        int clamped = Math.max(0, Math.min(tierLevel, tiers.size() - 1));
        Instant due = now.plus(tiers.get(clamped));
        ScheduledMessage<T> msg = new ScheduledMessage<>(id, payload, due, clamped);
        queue.offer(msg);
        return msg;
    }

    public synchronized List<ScheduledMessage<T>> drainDue(Instant now) {
        Objects.requireNonNull(now, "now");
        List<ScheduledMessage<T>> ready = new ArrayList<>();
        while (!queue.isEmpty() && !queue.peek().dueAt().isAfter(now)) {
            ready.add(queue.poll());
        }
        return ready;
    }

    public synchronized int pendingCount() { return queue.size(); }
}
