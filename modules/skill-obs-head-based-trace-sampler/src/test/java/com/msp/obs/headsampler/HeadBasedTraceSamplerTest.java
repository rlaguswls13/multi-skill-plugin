package com.msp.obs.headsampler;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class HeadBasedTraceSamplerTest {

    private static Clock mutableSecondClock(AtomicLong epochSeconds) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochSecond(epochSeconds.get()); }
        };
    }

    @Test
    void shouldProduceDeterministicHashRatioForSameTraceId() {
        double r1 = HeadBasedTraceSampler.computeHashRatio("4bf92f3577b34da6a3ce929d0e0e4736");
        double r2 = HeadBasedTraceSampler.computeHashRatio("4bf92f3577b34da6a3ce929d0e0e4736");

        assertEquals(r1, r2);
        assertTrue(r1 >= 0.0 && r1 < 1.0);
    }

    @Test
    void shouldEnforcePerSecondRateLimitAndResetOnNextSecond() {
        AtomicLong second = new AtomicLong(1_700_000_000L);
        HeadBasedTraceSampler sampler = new HeadBasedTraceSampler(1.0, 2, mutableSecondClock(second));

        HeadSamplingResult r1 = sampler.shouldSample("trace-1");
        HeadSamplingResult r2 = sampler.shouldSample("trace-2");
        HeadSamplingResult r3 = sampler.shouldSample("trace-3");

        assertEquals(HeadSamplingDecision.SAMPLED, r1.decision());
        assertEquals(1, r1.samplesInWindow());
        assertEquals(HeadSamplingDecision.SAMPLED, r2.decision());
        assertEquals(2, r2.samplesInWindow());
        assertEquals(HeadSamplingDecision.DROPPED_BY_RATE_LIMIT, r3.decision());
        assertFalse(r3.isSampled());

        // Advance clock by 1 second -> quota resets
        second.incrementAndGet();
        HeadSamplingResult r4 = sampler.shouldSample("trace-4");
        assertEquals(HeadSamplingDecision.SAMPLED, r4.decision());
        assertEquals(1, r4.samplesInWindow());
        assertEquals(1_700_000_001L, r4.windowEpochSecond());
    }

    @Test
    void shouldNotConsumeRateLimitQuotaWhenDroppedByRatio() {
        AtomicLong second = new AtomicLong(1_700_000_000L);
        // Find one traceId with hashRatio < 0.5 and one with hashRatio >= 0.5
        String lowTrace = null;
        String highTrace = null;
        for (int i = 0; i < 100 && (lowTrace == null || highTrace == null); i++) {
            String candidate = "trace-candidate-" + i;
            double ratio = HeadBasedTraceSampler.computeHashRatio(candidate);
            if (ratio < 0.5 && lowTrace == null) {
                lowTrace = candidate;
            } else if (ratio >= 0.5 && highTrace == null) {
                highTrace = candidate;
            }
        }
        assertNotNull(lowTrace);
        assertNotNull(highTrace);

        HeadBasedTraceSampler sampler = new HeadBasedTraceSampler(0.5, 1, mutableSecondClock(second));

        HeadSamplingResult dropped = sampler.shouldSample(highTrace);
        assertEquals(HeadSamplingDecision.DROPPED_BY_RATIO, dropped.decision());
        assertEquals(0, dropped.samplesInWindow());

        HeadSamplingResult sampled = sampler.shouldSample(lowTrace);
        assertEquals(HeadSamplingDecision.SAMPLED, sampled.decision());
        assertEquals(1, sampled.samplesInWindow());
    }

    @Test
    void shouldApproximatelyMatchConfiguredRatioAcrossManyTraces() {
        AtomicLong second = new AtomicLong(1_700_000_000L);
        HeadBasedTraceSampler sampler = new HeadBasedTraceSampler(0.25, 10_000, mutableSecondClock(second));

        int sampled = 0;
        int total = 2000;
        for (int i = 0; i < total; i++) {
            if (sampler.shouldSample("req-trace-" + i).isSampled()) {
                sampled++;
            }
        }
        double actualRate = (double) sampled / total;
        assertTrue(actualRate > 0.20 && actualRate < 0.30, "Expected ~0.25, got: " + actualRate);
    }

    @Test
    void shouldDropAllWhenRatioZeroOrMaxPerSecondZero() {
        AtomicLong second = new AtomicLong(1_700_000_000L);
        HeadBasedTraceSampler zeroRatio = new HeadBasedTraceSampler(0.0, 100, mutableSecondClock(second));
        assertEquals(HeadSamplingDecision.DROPPED_BY_RATIO, zeroRatio.shouldSample("t-1").decision());

        HeadBasedTraceSampler zeroRate = new HeadBasedTraceSampler(1.0, 0, mutableSecondClock(second));
        assertEquals(HeadSamplingDecision.DROPPED_BY_RATE_LIMIT, zeroRate.shouldSample("t-1").decision());
    }

    @Test
    void shouldRejectInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new HeadBasedTraceSampler(-0.1, 10));
        assertThrows(IllegalArgumentException.class, () -> new HeadBasedTraceSampler(1.1, 10));
        assertThrows(IllegalArgumentException.class, () -> new HeadBasedTraceSampler(0.5, -1));
        HeadBasedTraceSampler sampler = new HeadBasedTraceSampler(0.5, 10);
        assertThrows(IllegalArgumentException.class, () -> sampler.shouldSample("   "));
    }
}
