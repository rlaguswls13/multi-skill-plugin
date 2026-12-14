package com.msp.time.logicalclock;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Provides a thread-safe Lamport logical clock and an immutable Vector Clock for
 * distributed causality comparison ({@code BEFORE}, {@code AFTER}, {@code EQUAL}, {@code CONCURRENT}).
 */
public final class LamportVectorClock {

    public enum Relation { BEFORE, AFTER, EQUAL, CONCURRENT }

    public static final class LamportClock {
        private final AtomicLong counter = new AtomicLong(0);

        public long tick() { return counter.incrementAndGet(); }
        public long current() { return counter.get(); }
        public long receive(long remoteTime) {
            return counter.updateAndGet(local -> Math.max(local, remoteTime) + 1);
        }
    }

    public static final class VectorClock {
        private final Map<String, Long> clock;

        public VectorClock(Map<String, Long> clock) {
            this.clock = Map.copyOf(Objects.requireNonNull(clock, "clock"));
        }

        public static VectorClock empty() { return new VectorClock(Map.of()); }

        public VectorClock increment(String nodeId) {
            Objects.requireNonNull(nodeId, "nodeId");
            Map<String, Long> next = new LinkedHashMap<>(clock);
            next.merge(nodeId, 1L, Long::sum);
            return new VectorClock(next);
        }

        public VectorClock merge(VectorClock other) {
            Objects.requireNonNull(other, "other");
            Map<String, Long> merged = new LinkedHashMap<>(clock);
            other.clock.forEach((k, v) -> merged.merge(k, v, Math::max));
            return new VectorClock(merged);
        }

        public Relation compareTo(VectorClock other) {
            Objects.requireNonNull(other, "other");
            Set<String> keys = new HashSet<>(clock.keySet());
            keys.addAll(other.clock.keySet());
            boolean less = false, greater = false;
            for (String k : keys) {
                long a = clock.getOrDefault(k, 0L);
                long b = other.clock.getOrDefault(k, 0L);
                if (a < b) less = true;
                else if (a > b) greater = true;
            }
            if (less && greater) return Relation.CONCURRENT;
            if (less) return Relation.BEFORE;
            if (greater) return Relation.AFTER;
            return Relation.EQUAL;
        }

        public Map<String, Long> asMap() { return clock; }
    }

    private LamportVectorClock() {}
}
