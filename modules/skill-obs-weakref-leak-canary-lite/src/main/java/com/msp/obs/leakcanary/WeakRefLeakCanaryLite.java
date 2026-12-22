package com.msp.obs.leakcanary;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight WeakReference-based GC leak detector tracking objects expected to be reclaimed
 * and reporting suspects still strongly reachable past the configured grace period.
 */
public final class WeakRefLeakCanaryLite {

    public record LeakSuspect(long id, String label, String className, Instant watchedAt, Duration retainedFor) {}

    private static final class WatchedRef extends WeakReference<Object> {
        final long id;
        final String label;
        final String className;
        final Instant watchedAt;

        WatchedRef(long id, Object referent, String label, Instant watchedAt, ReferenceQueue<Object> queue) {
            super(referent, queue);
            this.id = id;
            this.label = label;
            this.className = referent.getClass().getName();
            this.watchedAt = watchedAt;
        }
    }

    private final Clock clock;
    private final Duration gracePeriod;
    private final ReferenceQueue<Object> refQueue = new ReferenceQueue<>();
    private final Map<Long, WatchedRef> watched = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(0);

    public WeakRefLeakCanaryLite(Clock clock, Duration gracePeriod) {
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
        this.gracePeriod = Objects.requireNonNull(gracePeriod, "gracePeriod cannot be null");
        if (gracePeriod.isNegative()) {
            throw new IllegalArgumentException("gracePeriod cannot be negative");
        }
    }

    public long watch(Object target, String label) {
        Objects.requireNonNull(target, "target cannot be null");
        Objects.requireNonNull(label, "label cannot be null");
        drainCleared();
        long id = idSeq.incrementAndGet();
        watched.put(id, new WatchedRef(id, target, label, clock.instant(), refQueue));
        return id;
    }

    public int drainCleared() {
        int cleared = 0;
        Reference<?> ref;
        while ((ref = refQueue.poll()) != null) {
            if (ref instanceof WatchedRef wr && watched.remove(wr.id) != null) {
                cleared++;
            }
        }
        watched.entrySet().removeIf(e -> e.getValue().get() == null);
        return cleared;
    }

    public List<LeakSuspect> retainedSuspects() {
        drainCleared();
        Instant now = clock.instant();
        List<LeakSuspect> suspects = new ArrayList<>();
        for (WatchedRef wr : watched.values()) {
            if (wr.get() != null) {
                Duration age = Duration.between(wr.watchedAt, now);
                if (!age.minus(gracePeriod).isNegative()) {
                    suspects.add(new LeakSuspect(wr.id, wr.label, wr.className, wr.watchedAt, age));
                }
            }
        }
        return List.copyOf(suspects);
    }

    public int watchedCount() {
        drainCleared();
        return watched.size();
    }
}
