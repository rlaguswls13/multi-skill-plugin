package com.msp.test.rateprobe;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitBurstProberTest {

    @Test
    void verifiesBurstCapacityDeterministically() {
        AtomicInteger tokens = new AtomicInteger(5);
        var report = RateLimitBurstProber.probeBurst(ts -> tokens.getAndDecrement() > 0, 1000L, 10);
        assertEquals(5, report.allowed());
        assertEquals(5, report.rejected());
        assertTrue(report.withinTolerance(5, 0));
    }

    @Test
    void verifiesSustainedThroughputOverSimulatedClock() {
        AtomicLong lastAllowed = new AtomicLong(-1000L);
        // Allows 1 request per 100ms
        var report = RateLimitBurstProber.probeSustained(ts -> {
            if (ts - lastAllowed.get() >= 100L) {
                lastAllowed.set(ts);
                return true;
            }
            return false;
        }, 0L, 50L, 10);
        assertEquals(5, report.allowed());
        assertEquals(0.5, report.allowRatio(), 1e-6);
    }

    @Test
    void handlesZeroRequests() {
        var report = RateLimitBurstProber.probeBurst(ts -> true, 0L, 0);
        assertEquals(0, report.totalRequests());
        assertEquals(0.0, report.allowRatio(), 1e-6);
    }
}
