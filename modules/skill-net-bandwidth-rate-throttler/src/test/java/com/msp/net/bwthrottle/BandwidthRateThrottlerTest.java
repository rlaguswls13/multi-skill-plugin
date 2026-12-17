package com.msp.net.bwthrottle;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class BandwidthRateThrottlerTest {

    @Test
    void enforcesBurstAndRefillsOverTime() {
        AtomicLong nanos = new AtomicLong(0L);
        var throttler = new BandwidthRateThrottler(1000, 500, nanos::get);

        assertTrue(throttler.tryAcquire(500));
        assertFalse(throttler.tryAcquire(1));

        nanos.addAndGet(250_000_000L); // 0.25s -> +250 bytes
        assertTrue(throttler.tryAcquire(250));
        assertFalse(throttler.tryAcquire(1));
    }

    @Test
    void computesExactWaitNanosForOversizedReserve() {
        AtomicLong nanos = new AtomicLong(0L);
        var throttler = new BandwidthRateThrottler(1000, 200, nanos::get);

        assertEquals(0L, throttler.reserveAndComputeWaitNanos(200));
        assertEquals(500_000_000L, throttler.reserveAndComputeWaitNanos(500));
    }

    @Test
    void validatesArguments() {
        assertThrows(IllegalArgumentException.class, () -> new BandwidthRateThrottler(0, 100));
        var throttler = new BandwidthRateThrottler(100, 100);
        assertThrows(IllegalArgumentException.class, () -> throttler.tryAcquire(0));
    }
}
