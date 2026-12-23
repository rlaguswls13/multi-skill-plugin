package com.msp.msg.timejoin;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Windowed event-time stream joiner matching left and right events by key within a time tolerance.
 */
public final class EventTimeStreamJoiner<K, L, R> {

    public record TimedRecord<K, V>(K key, Instant eventTime, V value) {
    }

    public record JoinedPair<K, L, R>(K key, TimedRecord<K, L> left, TimedRecord<K, R> right) {
    }

    private final Duration joinWindow;
    private final Map<K, List<TimedRecord<K, L>>> leftBuffer = new HashMap<>();
    private final Map<K, List<TimedRecord<K, R>>> rightBuffer = new HashMap<>();

    public EventTimeStreamJoiner(Duration joinWindow) {
        this.joinWindow = Objects.requireNonNull(joinWindow, "joinWindow must not be null");
        if (joinWindow.isNegative()) throw new IllegalArgumentException("joinWindow must be >= 0");
    }

    public synchronized List<JoinedPair<K, L, R>> onLeft(K key, Instant eventTime, L value) {
        TimedRecord<K, L> rec = new TimedRecord<>(key, eventTime, value);
        leftBuffer.computeIfAbsent(key, k -> new ArrayList<>()).add(rec);
        List<JoinedPair<K, L, R>> matches = new ArrayList<>();
        for (TimedRecord<K, R> r : rightBuffer.getOrDefault(key, List.of())) {
            if (withinWindow(eventTime, r.eventTime())) {
                matches.add(new JoinedPair<>(key, rec, r));
            }
        }
        return List.copyOf(matches);
    }

    public synchronized List<JoinedPair<K, L, R>> onRight(K key, Instant eventTime, R value) {
        TimedRecord<K, R> rec = new TimedRecord<>(key, eventTime, value);
        rightBuffer.computeIfAbsent(key, k -> new ArrayList<>()).add(rec);
        List<JoinedPair<K, L, R>> matches = new ArrayList<>();
        for (TimedRecord<K, L> l : leftBuffer.getOrDefault(key, List.of())) {
            if (withinWindow(l.eventTime(), eventTime)) {
                matches.add(new JoinedPair<>(key, l, rec));
            }
        }
        return List.copyOf(matches);
    }

    public synchronized void evictBefore(Instant watermark) {
        Instant cutoff = watermark.minus(joinWindow);
        leftBuffer.values().forEach(list -> list.removeIf(r -> r.eventTime().isBefore(cutoff)));
        rightBuffer.values().forEach(list -> list.removeIf(r -> r.eventTime().isBefore(cutoff)));
    }

    private boolean withinWindow(Instant a, Instant b) {
        Duration diff = Duration.between(a, b).abs();
        return !diff.minus(joinWindow).isPositive();
    }
}
