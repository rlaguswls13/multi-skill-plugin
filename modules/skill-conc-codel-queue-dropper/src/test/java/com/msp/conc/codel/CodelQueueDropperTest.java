package com.msp.conc.codel;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class CodelQueueDropperTest {

    private static long ms(long millis) {
        return Duration.ofMillis(millis).toNanos();
    }

    @Test
    void deliversAllItemsWithoutDropsWhenSojournBelowTarget() {
        AtomicLong clock = new AtomicLong(0L);
        CodelQueueDropper<String> dropper = new CodelQueueDropper<>(
                CodelConfig.of(Duration.ofMillis(10), Duration.ofMillis(100), 16),
                clock::get
        );

        assertTrue(dropper.enqueue("req-1"));
        clock.addAndGet(ms(4));
        assertEquals(Optional.of("req-1"), dropper.dequeue());

        assertTrue(dropper.enqueue("req-2"));
        clock.addAndGet(ms(9));
        assertEquals(Optional.of("req-2"), dropper.dequeue());

        CodelSnapshot snap = dropper.snapshot();
        assertFalse(snap.dropping());
        assertEquals(2L, snap.totalDelivered());
        assertEquals(0L, snap.totalSojournDropped());
    }

    @Test
    void toleratesBriefBurstAboveTargetShorterThanInterval() {
        AtomicLong clock = new AtomicLong(0L);
        CodelQueueDropper<String> dropper = new CodelQueueDropper<>(
                CodelConfig.of(Duration.ofMillis(10), Duration.ofMillis(100), 16),
                clock::get
        );

        dropper.enqueue("burst-1");
        dropper.enqueue("burst-2");

        // 50ms sojourn (> 10ms target, but first observation sets firstAboveTime = 50 + 100 = 150ms)
        clock.set(ms(50));
        assertEquals(Optional.of("burst-1"), dropper.dequeue());
        assertFalse(dropper.isDropping());

        // 120ms (< 150ms interval expiry) -> still no drop
        clock.set(ms(120));
        assertEquals(Optional.of("burst-2"), dropper.dequeue());
        assertFalse(dropper.isDropping());
        assertEquals(0L, dropper.snapshot().totalSojournDropped());
    }

    @Test
    void entersDroppingStateAfterSustainedDelayExceedsInterval() {
        AtomicLong clock = new AtomicLong(0L);
        CodelQueueDropper<String> dropper = new CodelQueueDropper<>(
                CodelConfig.of(Duration.ofMillis(10), Duration.ofMillis(100), 16),
                clock::get
        );

        dropper.enqueue("old-1");
        dropper.enqueue("old-2");
        dropper.enqueue("old-3");

        // First observation above target at t=20ms -> firstAboveTime = 120ms
        clock.set(ms(20));
        assertEquals(Optional.of("old-1"), dropper.dequeue());
        assertFalse(dropper.isDropping());

        // Sustained above target at t=125ms (>= 120ms) -> drops old-2 and delivers old-3
        clock.set(ms(125));
        assertEquals(Optional.of("old-3"), dropper.dequeue());
        assertTrue(dropper.isDropping());
        assertEquals(1L, dropper.snapshot().totalSojournDropped());
        assertEquals(2L, dropper.snapshot().totalDelivered());
    }

    @Test
    void exitsDroppingStateWhenFreshLowSojournItemArrives() {
        AtomicLong clock = new AtomicLong(0L);
        CodelQueueDropper<String> dropper = new CodelQueueDropper<>(
                CodelConfig.of(Duration.ofMillis(10), Duration.ofMillis(50), 16),
                clock::get
        );

        dropper.enqueue("stale-1");
        dropper.enqueue("stale-2");
        dropper.enqueue("stale-3");

        clock.set(ms(20));
        assertEquals(Optional.of("stale-1"), dropper.dequeue());

        clock.set(ms(80)); // triggers dropping state (stale-2 dropped, stale-3 delivered)
        assertEquals(Optional.of("stale-3"), dropper.dequeue());
        assertTrue(dropper.isDropping());

        // Enqueue a fresh item and dequeue immediately (sojourn = 2ms < 10ms)
        dropper.enqueue("fresh-4");
        clock.addAndGet(ms(2));
        assertEquals(Optional.of("fresh-4"), dropper.dequeue());
        assertFalse(dropper.isDropping());
    }

    @Test
    void enforcesMaxQueueCapacityAndHandlesEmptyDequeue() {
        AtomicLong clock = new AtomicLong(0L);
        CodelQueueDropper<Integer> dropper = new CodelQueueDropper<>(
                CodelConfig.of(Duration.ofMillis(5), Duration.ofMillis(50), 2),
                clock::get
        );

        assertEquals(Optional.empty(), dropper.dequeue());
        assertTrue(dropper.enqueue(1));
        assertTrue(dropper.enqueue(2));
        assertFalse(dropper.enqueue(3));

        assertEquals(2, dropper.size());
        assertEquals(1L, dropper.snapshot().totalCapacityDropped());
    }

    @Test
    void validatesConfigurationAndNullInputs() {
        assertThrows(IllegalArgumentException.class, () ->
                CodelConfig.of(Duration.ZERO, Duration.ofMillis(100), 10));
        assertThrows(IllegalArgumentException.class, () ->
                CodelConfig.of(Duration.ofMillis(100), Duration.ofMillis(50), 10));
        assertThrows(IllegalArgumentException.class, () ->
                CodelConfig.of(Duration.ofMillis(5), Duration.ofMillis(50), 0));

        CodelQueueDropper<String> dropper = new CodelQueueDropper<>(CodelConfig.defaults());
        assertThrows(NullPointerException.class, () -> dropper.enqueue(null));
    }
}
