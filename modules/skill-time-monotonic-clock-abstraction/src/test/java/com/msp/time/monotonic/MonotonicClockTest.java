package com.msp.time.monotonic;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class MonotonicClockTest {

    @Test
    void advancesDeterministicallyAndComputesElapsed() {
        var clock = MonotonicClock.fake(1_000L);
        long start = clock.nanoTime();
        clock.advance(Duration.ofMillis(250));
        assertEquals(Duration.ofMillis(250), clock.elapsedSince(start));
    }

    @Test
    void systemClockIsNonDecreasing() {
        var sys = MonotonicClock.system();
        long t1 = sys.nanoTime();
        long t2 = sys.nanoTime();
        assertTrue(t2 >= t1);
    }

    @Test
    void rejectsNegativeAdvance() {
        var clock = MonotonicClock.fake(0L);
        assertThrows(IllegalArgumentException.class, () -> clock.advance(Duration.ofMillis(-1)));
    }
}
