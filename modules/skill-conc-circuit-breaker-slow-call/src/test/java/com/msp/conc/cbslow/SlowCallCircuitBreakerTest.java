package com.msp.conc.cbslow;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class SlowCallCircuitBreakerTest {

    @Test
    void tripsOpenWhenSlowCallRatioReachesThreshold() {
        AtomicLong nanos = new AtomicLong(0);
        var cb = new SlowCallCircuitBreaker(4, 4, Duration.ofMillis(100), 0.5, Duration.ofSeconds(5), nanos::get);

        cb.recordDuration(Duration.ofMillis(20));
        cb.recordDuration(Duration.ofMillis(30));
        cb.recordDuration(Duration.ofMillis(150));
        assertEquals(SlowCallCircuitBreaker.State.CLOSED, cb.state());
        cb.recordDuration(Duration.ofMillis(200)); // 2/4 = 0.5
        assertEquals(SlowCallCircuitBreaker.State.OPEN, cb.state());
        assertThrows(SlowCallCircuitBreaker.SlowCircuitOpenException.class, () -> cb.execute(() -> "nope"));
    }

    @Test
    void measuresExecutionDurationViaNanoClock() {
        AtomicLong nanos = new AtomicLong(0);
        var cb = new SlowCallCircuitBreaker(2, 2, Duration.ofMillis(50), 0.5, Duration.ofSeconds(5), nanos::get);

        String v1 = cb.execute(() -> { nanos.addAndGet(Duration.ofMillis(10).toNanos()); return "fast"; });
        String v2 = cb.execute(() -> { nanos.addAndGet(Duration.ofMillis(80).toNanos()); return "slow"; });
        assertEquals("fast", v1);
        assertEquals("slow", v2);
        assertEquals(SlowCallCircuitBreaker.State.OPEN, cb.state());
    }

    @Test
    void recoversToClosedAfterFastHalfOpenProbe() {
        AtomicLong nanos = new AtomicLong(0);
        var cb = new SlowCallCircuitBreaker(2, 2, Duration.ofMillis(50), 0.5, Duration.ofSeconds(1), nanos::get);

        cb.recordDuration(Duration.ofMillis(60));
        cb.recordDuration(Duration.ofMillis(60));
        assertEquals(SlowCallCircuitBreaker.State.OPEN, cb.state());

        nanos.addAndGet(Duration.ofSeconds(2).toNanos());
        assertEquals(SlowCallCircuitBreaker.State.HALF_OPEN, cb.state());

        cb.recordDuration(Duration.ofMillis(10));
        assertEquals(SlowCallCircuitBreaker.State.CLOSED, cb.state());
    }

    @Test
    void reopensIfHalfOpenProbeIsStillSlow() {
        AtomicLong nanos = new AtomicLong(0);
        var cb = new SlowCallCircuitBreaker(2, 2, Duration.ofMillis(50), 0.5, Duration.ofSeconds(1), nanos::get);

        cb.recordDuration(Duration.ofMillis(100));
        cb.recordDuration(Duration.ofMillis(100));
        nanos.addAndGet(Duration.ofSeconds(2).toNanos());
        assertEquals(SlowCallCircuitBreaker.State.HALF_OPEN, cb.state());

        cb.recordDuration(Duration.ofMillis(90));
        assertEquals(SlowCallCircuitBreaker.State.OPEN, cb.state());
    }

    @Test
    void validatesConfigurationParameters() {
        assertThrows(IllegalArgumentException.class, () ->
                new SlowCallCircuitBreaker(0, 1, Duration.ofMillis(10), 0.5, Duration.ofSeconds(1), System::nanoTime));
        assertThrows(IllegalArgumentException.class, () ->
                new SlowCallCircuitBreaker(4, 2, Duration.ofMillis(10), 1.5, Duration.ofSeconds(1), System::nanoTime));
    }
}
