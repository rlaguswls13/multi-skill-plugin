package com.msp.conc.littlelaw;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class LittleLawCapacityEstimatorTest {

    @Test
    void computesExactLittleLawIdentities() {
        // lambda = 200 req/s, W = 50ms (0.05s) -> L = 10.0
        double l = LittleLawCapacityEstimator.estimateConcurrency(200.0, Duration.ofMillis(50));
        assertEquals(10.0, l, 1e-9);

        // lambda = L / W = 10 / 0.05 = 200 req/s
        double lambda = LittleLawCapacityEstimator.estimateArrivalRate(10.0, Duration.ofMillis(50));
        assertEquals(200.0, lambda, 1e-9);

        // W = L / lambda = 10 / 200 = 50ms
        Duration w = LittleLawCapacityEstimator.estimateLatency(10.0, 200.0);
        assertEquals(Duration.ofMillis(50), w);
    }

    @Test
    void recommendsConcurrencyThreadPoolAndQueueWithHeadroom() {
        // lambda = 100 req/s, W = 100ms -> L = 10.0
        // headroom = 1.25 -> recommendedConcurrency = ceil(12.5) = 13
        // targetUtilization = 0.8 -> recommendedThreads = ceil(12.5 / 0.8) = ceil(15.625) = 16
        // burstWindow = 2s -> recommendedQueue = ceil(100 * 2 * 1.25) = 250
        CapacityEstimate estimate = LittleLawCapacityEstimator.estimateCapacity(
                100.0,
                Duration.ofMillis(100),
                1.25,
                0.8,
                Duration.ofSeconds(2)
        );

        assertEquals(10.0, estimate.meanConcurrency(), 1e-9);
        assertEquals(13, estimate.recommendedConcurrency());
        assertEquals(16, estimate.recommendedThreadPoolSize());
        assertEquals(250, estimate.recommendedQueueCapacity());
    }

    @Test
    void realTimeEstimatorTracksRollingWindowAndEvictsExpiredArrivals() {
        AtomicLong clock = new AtomicLong(0L);
        LittleLawCapacityEstimator estimator = new LittleLawCapacityEstimator(
                Duration.ofSeconds(5),
                1.0, // exact latest latency
                1.2,
                0.8,
                Duration.ofSeconds(1),
                clock::get
        );

        // 50 requests in 5-second window -> lambda = 10 req/s, W = 200ms -> L = 2.0
        for (int i = 0; i < 50; i++) {
            estimator.recordRequest(Duration.ofMillis(200));
            clock.addAndGet(Duration.ofMillis(50).toNanos());
        }

        CapacityEstimate active = estimator.currentEstimate();
        assertEquals(10.0, active.arrivalRatePerSecond(), 1e-9);
        assertEquals(0.2, active.averageLatencySeconds(), 1e-9);
        assertEquals(2.0, active.meanConcurrency(), 1e-9);
        assertEquals(3, active.recommendedConcurrency()); // ceil(2.0 * 1.2) = 3
        assertEquals(3, active.recommendedThreadPoolSize()); // ceil(2.4 / 0.8) = 3
        assertEquals(12, active.recommendedQueueCapacity()); // ceil(10 * 1 * 1.2) = 12

        // Advance clock past observation window -> all arrivals expire
        clock.addAndGet(Duration.ofSeconds(10).toNanos());
        assertEquals(0, estimator.activeWindowCount());
        assertEquals(0.0, estimator.currentEstimate().arrivalRatePerSecond(), 1e-9);
        assertEquals(50L, estimator.totalRecordedRequests());
    }

    @Test
    void handlesZeroTrafficGracefully() {
        CapacityEstimate zero = LittleLawCapacityEstimator.estimateCapacity(0.0, Duration.ofMillis(50), 1.5);
        assertEquals(0.0, zero.meanConcurrency(), 1e-9);
        assertEquals(0, zero.recommendedConcurrency());
        assertEquals(0, zero.recommendedThreadPoolSize());
        assertEquals(0, zero.recommendedQueueCapacity());
    }

    @Test
    void validatesInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () ->
                LittleLawCapacityEstimator.estimateConcurrency(-1.0, Duration.ofMillis(10)));
        assertThrows(IllegalArgumentException.class, () ->
                LittleLawCapacityEstimator.estimateConcurrency(10.0, Duration.ofMillis(-5)));
        assertThrows(IllegalArgumentException.class, () ->
                LittleLawCapacityEstimator.estimateArrivalRate(5.0, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () ->
                LittleLawCapacityEstimator.estimateLatency(5.0, 0.0));
        assertThrows(IllegalArgumentException.class, () ->
                LittleLawCapacityEstimator.estimateCapacity(10.0, Duration.ofMillis(10), 0.9));
        assertThrows(IllegalArgumentException.class, () ->
                LittleLawCapacityEstimator.estimateCapacity(10.0, Duration.ofMillis(10), 1.2, 0.0, Duration.ofSeconds(1)));
    }
}
