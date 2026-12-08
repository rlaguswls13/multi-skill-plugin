package com.msp.conc.aimd;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AimdConcurrencyLimiterTest {

    @Test
    void additiveIncreaseUpToMaxLimitOnHealthyCompletions() {
        AtomicLong clock = new AtomicLong(1_000_000L);
        AimdConfig config = AimdConfig.builder()
                .minLimit(2)
                .maxLimit(6)
                .initialLimit(3)
                .backoffRatio(0.5)
                .rttThreshold(Duration.ofMillis(100))
                .additiveIncrement(1)
                .build();
        AimdConcurrencyLimiter limiter = new AimdConcurrencyLimiter(config, clock::get);

        for (int i = 0; i < 10; i++) {
            try (AimdConcurrencyLimiter.Permit permit = limiter.tryAcquire().orElseThrow()) {
                clock.addAndGet(Duration.ofMillis(20).toNanos());
                permit.onSuccess();
            }
        }

        assertEquals(6, limiter.currentLimit());
        assertEquals(0, limiter.inFlight());
        assertEquals(10, limiter.snapshot().totalAcquired());
    }

    @Test
    void multiplicativeDecreaseOnDropDownToMinLimit() {
        AtomicLong clock = new AtomicLong(0L);
        AimdConfig config = AimdConfig.of(2, 20, 10, 0.5, Duration.ofMillis(100));
        AimdConcurrencyLimiter limiter = new AimdConcurrencyLimiter(config, clock::get);

        AimdConcurrencyLimiter.Permit p1 = limiter.tryAcquire().orElseThrow();
        p1.onDrop();
        assertEquals(5, limiter.currentLimit());

        AimdConcurrencyLimiter.Permit p2 = limiter.tryAcquire().orElseThrow();
        p2.onDrop();
        assertEquals(2, limiter.currentLimit());

        AimdConcurrencyLimiter.Permit p3 = limiter.tryAcquire().orElseThrow();
        p3.onDrop();
        assertEquals(2, limiter.currentLimit());
        assertEquals(3, limiter.snapshot().totalDropped());
    }

    @Test
    void rttAboveThresholdTriggersMultiplicativeDecrease() {
        AtomicLong clock = new AtomicLong(0L);
        AimdConfig config = AimdConfig.of(1, 50, 20, 0.8, Duration.ofMillis(50));
        AimdConcurrencyLimiter limiter = new AimdConcurrencyLimiter(config, clock::get);

        try (AimdConcurrencyLimiter.Permit permit = limiter.tryAcquire().orElseThrow()) {
            clock.addAndGet(Duration.ofMillis(80).toNanos());
            assertFalse(permit.isReleased());
        }

        assertEquals(16, limiter.currentLimit());
        assertEquals(0, limiter.inFlight());
    }

    @Test
    void tryAcquireRejectsWhenSaturatedAndRecoversAfterRelease() {
        AtomicLong clock = new AtomicLong(0L);
        AimdConfig config = AimdConfig.of(1, 5, 2, 0.5, Duration.ofMillis(100));
        AimdConcurrencyLimiter limiter = new AimdConcurrencyLimiter(config, clock::get);

        AimdConcurrencyLimiter.Permit p1 = limiter.tryAcquire().orElseThrow();
        AimdConcurrencyLimiter.Permit p2 = limiter.tryAcquire().orElseThrow();
        Optional<AimdConcurrencyLimiter.Permit> rejected = limiter.tryAcquire();

        assertTrue(rejected.isEmpty());
        assertEquals(2, limiter.inFlight());
        assertEquals(1, limiter.snapshot().totalRejected());

        p1.onSuccess();
        assertEquals(1, limiter.inFlight());
        assertTrue(limiter.tryAcquire().isPresent());
        p2.onIgnore();
    }

    @Test
    void onIgnoreDoesNotMutateLimitAndPermitReleaseIsIdempotent() {
        AtomicLong clock = new AtomicLong(0L);
        AimdConfig config = AimdConfig.of(1, 10, 5, 0.5, Duration.ofMillis(100));
        AimdConcurrencyLimiter limiter = new AimdConcurrencyLimiter(config, clock::get);

        AimdConcurrencyLimiter.Permit permit = limiter.tryAcquire().orElseThrow();
        permit.onIgnore();
        permit.onDrop();
        permit.close();

        assertTrue(permit.isReleased());
        assertEquals(5, limiter.currentLimit());
        assertEquals(0, limiter.inFlight());
        assertEquals(0, limiter.snapshot().totalDropped());
    }

    @Test
    void concurrentStressMaintainsInFlightBounds() throws Exception {
        AimdConfig config = AimdConfig.of(2, 8, 4, 0.75, Duration.ofMillis(500));
        AimdConcurrencyLimiter limiter = new AimdConcurrencyLimiter(config);

        int threads = 16;
        int iterationsPerThread = 200;
        AtomicInteger maxObservedInFlight = new AtomicInteger(0);
        CountDownLatch startGate = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    try {
                        startGate.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int i = 0; i < iterationsPerThread; i++) {
                        Optional<AimdConcurrencyLimiter.Permit> opt = limiter.tryAcquire();
                        if (opt.isPresent()) {
                            try (AimdConcurrencyLimiter.Permit permit = opt.get()) {
                                int current = limiter.inFlight();
                                maxObservedInFlight.accumulateAndGet(current, Math::max);
                                if (i % 17 == 0) {
                                    permit.onDrop();
                                } else {
                                    permit.onSuccess();
                                }
                            }
                        }
                    }
                }));
            }
            startGate.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
        }

        assertEquals(0, limiter.inFlight());
        assertTrue(maxObservedInFlight.get() <= config.maxLimit());
        assertTrue(limiter.currentLimit() >= config.minLimit() && limiter.currentLimit() <= config.maxLimit());
    }

    @Test
    void invalidConfigurationThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class,
                () -> AimdConfig.of(0, 10, 5, 0.5, Duration.ofMillis(10)));
        assertThrows(IllegalArgumentException.class,
                () -> AimdConfig.of(10, 5, 5, 0.5, Duration.ofMillis(10)));
        assertThrows(IllegalArgumentException.class,
                () -> AimdConfig.of(2, 10, 1, 0.5, Duration.ofMillis(10)));
        assertThrows(IllegalArgumentException.class,
                () -> AimdConfig.of(2, 10, 5, 1.0, Duration.ofMillis(10)));
        assertThrows(IllegalArgumentException.class,
                () -> AimdConfig.of(2, 10, 5, 0.0, Duration.ofMillis(10)));
        assertThrows(IllegalArgumentException.class,
                () -> AimdConfig.of(2, 10, 5, 0.5, Duration.ZERO));
    }
}
