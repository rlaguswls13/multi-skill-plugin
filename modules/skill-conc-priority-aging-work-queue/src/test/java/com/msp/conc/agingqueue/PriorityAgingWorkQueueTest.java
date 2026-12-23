package com.msp.conc.agingqueue;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PriorityAgingWorkQueueTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void agingPreventsStarvationOfLowPriorityTask() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var queue = new PriorityAgingWorkQueue<String>(mutableClock(now), 2.0); // +2 priority/sec

        queue.offer("low-old", 1.0);
        now.set(now.get().plusSeconds(10)); // effective priority of low-old = 21.0
        queue.offer("high-new", 10.0);      // effective priority = 10.0

        assertEquals(Optional.of("low-old"), queue.poll());
        assertEquals(Optional.of("high-new"), queue.poll());
        assertEquals(Optional.empty(), queue.poll());
    }

    @Test
    void respectsBasePriorityWhenEnqueuedSimultaneously() {
        Clock fixed = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        var queue = new PriorityAgingWorkQueue<String>(fixed, 1.0);
        queue.offer("p1", 1.0);
        queue.offer("p5", 5.0);
        assertEquals(Optional.of("p5"), queue.poll());
        assertEquals(Optional.of("p1"), queue.poll());
    }

    @Test
    void rejectsNegativeBoost() {
        assertThrows(IllegalArgumentException.class,
                () -> new PriorityAgingWorkQueue<>(Clock.systemUTC(), -1.0));
    }
}
