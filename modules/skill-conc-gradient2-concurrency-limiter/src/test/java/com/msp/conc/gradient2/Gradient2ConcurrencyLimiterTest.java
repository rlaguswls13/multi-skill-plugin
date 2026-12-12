package com.msp.conc.gradient2;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class Gradient2ConcurrencyLimiterTest {

    @Test
    void healthySteadyRttIncreasesLimitSmoothlyUpToMax() {
        AtomicLong clock = new AtomicLong(0L);
        Gradient2Config config = Gradient2Config.builder()
                .minLimit(2)
                .maxLimit(30)
                .initialLimit(10)
                .shortAlpha(0.5)
                .longAlpha(0.05)
                .smoothing(0.25)
                .queueSize(4)
                .build();
        Gradient2ConcurrencyLimiter limiter = new Gradient2ConcurrencyLimiter(config, clock::get);

        int previous = limiter.currentLimit();
        for (int i = 0; i < 40; i++) {
            try (Gradient2ConcurrencyLimiter.Permit permit = limiter.tryAcquire().orElseThrow()) {
                clock.addAndGet(Duration.ofMillis(20).toNanos());
                permit.onSuccess();
            }
            assertTrue(limiter.currentLimit() >= previous);
            previous = limiter.currentLimit();
        }
        assertEquals(30, limiter.currentLimit());
        assertEquals(1.0, limiter.lastGradient(), 1e-9);
    }

    @Test
    void elevatedShortRttReducesGradientAndContractsLimit() {
        AtomicLong clock = new AtomicLong(0L);
        Gradient2Config config = Gradient2Config.builder()
                .minLimit(4)
                .maxLimit(100)
                .initialLimit(40)
                .shortAlpha(0.8)
                .longAlpha(0.05)
                .smoothing(0.5)
                .queueSize(4)
                .build();
        Gradient2ConcurrencyLimiter limiter = new Gradient2ConcurrencyLimiter(config, clock::get);

        // Establish baseline RTT = 10ms
        for (int i = 0; i < 10; i++) {
            limiter.recordSample(Duration.ofMillis(10).toNanos());
        }
        int limitBeforeSpike = limiter.currentLimit();

        // Inject RTT spike = 100ms (10x baseline) -> gradient clamped at 0.5
        for (int i = 0; i < 5; i++) {
            limiter.recordSample(Duration.ofMillis(100).toNanos());
        }

        Gradient2Snapshot snap = limiter.snapshot();
        assertTrue(snap.shortRttNanos() > snap.longRttNanos());
        assertTrue(snap.lastGradient() >= 0.5 && snap.lastGradient() < 1.0);
        assertTrue(snap.currentLimit() < limitBeforeSpike);
    }

    @Test
    void gradientIsAlwaysClampedBetweenHalfAndOne() {
        Gradient2Config config = Gradient2Config.builder()
                .minLimit(2)
                .maxLimit(50)
                .initialLimit(20)
                .shortAlpha(1.0)
                .longAlpha(0.05)
                .smoothing(0.5)
                .build();
        Gradient2ConcurrencyLimiter limiter = new Gradient2ConcurrencyLimiter(config);

        limiter.recordSample(10_000_000L); // 10ms baseline
        limiter.recordSample(1_000_000_000L); // 1000ms massive spike
        assertEquals(0.5, limiter.lastGradient(), 1e-9);

        // Sudden improvement far below longRtt -> clamped at 1.0
        limiter.recordSample(100_000L);
        assertEquals(1.0, limiter.lastGradient(), 1e-9);
    }

    @Test
    void rejectsWhenInFlightReachesCurrentLimitAndTracksDropIgnore() {
        AtomicLong clock = new AtomicLong(0L);
        Gradient2Config config = Gradient2Config.of(1, 10, 2);
        Gradient2ConcurrencyLimiter limiter = new Gradient2ConcurrencyLimiter(config, clock::get);

        Gradient2ConcurrencyLimiter.Permit p1 = limiter.tryAcquire().orElseThrow();
        Gradient2ConcurrencyLimiter.Permit p2 = limiter.tryAcquire().orElseThrow();
        assertEquals(Optional.empty(), limiter.tryAcquire());
        assertEquals(2, limiter.inFlight());

        p1.onIgnore(); // does not change limit
        assertEquals(2, limiter.currentLimit());
        assertEquals(1, limiter.inFlight());

        p2.onDrop();
        p2.close(); // idempotent
        assertEquals(0, limiter.inFlight());
        assertEquals(1L, limiter.snapshot().totalRejected());
        assertEquals(1L, limiter.snapshot().totalDropped());
        assertTrue(limiter.estimatedLimit() < 2.0);
    }

    @Test
    void validatesConfigurationAndNegativeSamples() {
        assertThrows(IllegalArgumentException.class, () -> Gradient2Config.of(0, 10, 5));
        assertThrows(IllegalArgumentException.class, () -> Gradient2Config.of(10, 5, 5));
        assertThrows(IllegalArgumentException.class, () -> Gradient2Config.of(2, 10, 12));
        assertThrows(IllegalArgumentException.class, () ->
                Gradient2Config.builder().shortAlpha(0.2).longAlpha(0.5).build());
        assertThrows(IllegalArgumentException.class, () ->
                Gradient2Config.builder().rttTolerance(0.9).build());
        assertThrows(IllegalArgumentException.class, () ->
                Gradient2Config.builder().smoothing(0.0).build());

        Gradient2ConcurrencyLimiter limiter = new Gradient2ConcurrencyLimiter(Gradient2Config.of(1, 10, 5));
        assertThrows(IllegalArgumentException.class, () -> limiter.recordSample(-1L));
    }

    @Test
    void recoversSmoothlyAfterTemporaryCongestionEnds() {
        Gradient2Config config = Gradient2Config.builder()
                .minLimit(2)
                .maxLimit(50)
                .initialLimit(20)
                .shortAlpha(0.6)
                .longAlpha(0.1)
                .smoothing(0.3)
                .queueSize(4)
                .build();
        Gradient2ConcurrencyLimiter limiter = new Gradient2ConcurrencyLimiter(config);

        for (int i = 0; i < 10; i++) {
            limiter.recordSample(10_000_000L);
        }
        int peak = limiter.currentLimit();

        // Congestion phase
        for (int i = 0; i < 8; i++) {
            limiter.recordSample(80_000_000L);
        }
        int trough = limiter.currentLimit();
        assertTrue(trough < peak);

        // Recovery phase back to 10ms
        for (int i = 0; i < 15; i++) {
            limiter.recordSample(10_000_000L);
        }
        assertTrue(limiter.currentLimit() > trough);
    }
}
