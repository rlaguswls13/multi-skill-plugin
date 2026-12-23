package com.msp.conc.agingqueue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Starvation-free priority work queue that boosts effective priority proportionally to wait age.
 */
public final class PriorityAgingWorkQueue<T> {

    private record Entry<T>(T item, double basePriority, Instant enqueuedAt, long seq) {
    }

    private final Clock clock;
    private final double boostPerSecond;
    private final List<Entry<T>> items = new ArrayList<>();
    private long sequence = 0;

    public PriorityAgingWorkQueue(Clock clock, double boostPerSecond) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (boostPerSecond < 0) {
            throw new IllegalArgumentException("boostPerSecond must be >= 0");
        }
        this.boostPerSecond = boostPerSecond;
    }

    public synchronized void offer(T item, double basePriority) {
        Objects.requireNonNull(item, "item must not be null");
        items.add(new Entry<>(item, basePriority, clock.instant(), sequence++));
    }

    public synchronized Optional<T> poll() {
        if (items.isEmpty()) return Optional.empty();
        Instant now = clock.instant();
        int bestIdx = 0;
        double bestScore = effectivePriority(items.get(0), now);
        for (int i = 1; i < items.size(); i++) {
            double score = effectivePriority(items.get(i), now);
            if (score > bestScore || (score == bestScore && items.get(i).seq() < items.get(bestIdx).seq())) {
                bestScore = score;
                bestIdx = i;
            }
        }
        return Optional.of(items.remove(bestIdx).item());
    }

    public synchronized int size() {
        return items.size();
    }

    private double effectivePriority(Entry<T> e, Instant now) {
        double waitSeconds = Math.max(0.0, Duration.between(e.enqueuedAt(), now).toNanos() / 1_000_000_000.0);
        return e.basePriority() + waitSeconds * boostPerSecond;
    }
}
