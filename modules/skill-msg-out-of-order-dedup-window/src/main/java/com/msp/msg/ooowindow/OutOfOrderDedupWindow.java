package com.msp.msg.ooowindow;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Watermark-based stream filter that deduplicates events by ID within a bounded lateness window
 * and emits buffered out-of-order events in strict event-time order.
 */
public final class OutOfOrderDedupWindow<T> {

    public record TimedEvent<T>(String eventId, Instant eventTime, T payload) {
        public TimedEvent {
            Objects.requireNonNull(eventId, "eventId cannot be null");
            Objects.requireNonNull(eventTime, "eventTime cannot be null");
        }
    }

    private final Duration allowedLateness;
    private final PriorityQueue<TimedEvent<T>> buffer = new PriorityQueue<>(
            Comparator.comparing((TimedEvent<T> e) -> e.eventTime()).thenComparing(TimedEvent::eventId));
    private final Map<String, Instant> seenIds = new HashMap<>();
    private Instant maxSeenEventTime = Instant.EPOCH;
    private long droppedLateOrDupCount = 0;

    public OutOfOrderDedupWindow(Duration allowedLateness) {
        this.allowedLateness = Objects.requireNonNull(allowedLateness, "allowedLateness cannot be null");
        if (allowedLateness.isNegative()) {
            throw new IllegalArgumentException("allowedLateness cannot be negative");
        }
    }

    public synchronized List<TimedEvent<T>> ingest(TimedEvent<T> event) {
        Objects.requireNonNull(event, "event cannot be null");
        if (seenIds.containsKey(event.eventId())) {
            droppedLateOrDupCount++;
            return List.of();
        }
        Instant watermark = maxSeenEventTime.minus(allowedLateness);
        if (!maxSeenEventTime.equals(Instant.EPOCH) && event.eventTime().isBefore(watermark)) {
            droppedLateOrDupCount++;
            return List.of();
        }
        seenIds.put(event.eventId(), event.eventTime());
        buffer.add(event);
        if (event.eventTime().isAfter(maxSeenEventTime)) {
            maxSeenEventTime = event.eventTime();
        }
        Instant newWatermark = maxSeenEventTime.minus(allowedLateness);
        List<TimedEvent<T>> ready = new ArrayList<>();
        while (!buffer.isEmpty() && !buffer.peek().eventTime().isAfter(newWatermark)) {
            ready.add(buffer.poll());
        }
        Instant evictionCutoff = newWatermark.minus(allowedLateness);
        seenIds.entrySet().removeIf(e -> e.getValue().isBefore(evictionCutoff));
        return List.copyOf(ready);
    }

    public synchronized List<TimedEvent<T>> flushAll() {
        List<TimedEvent<T>> out = new ArrayList<>(buffer.size());
        while (!buffer.isEmpty()) {
            out.add(buffer.poll());
        }
        return List.copyOf(out);
    }

    public synchronized long droppedCount() {
        return droppedLateOrDupCount;
    }
}
