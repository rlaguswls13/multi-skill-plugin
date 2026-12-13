package com.msp.conc.creditbucket;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class QuotaBurstCreditBucketTest {

    @Test
    void spendsBaselineFirstThenBurstCreditsAndFallsBackToBaselineWhenDepleted() {
        AtomicLong clock = new AtomicLong(0L);
        BurstCreditConfig cfg = BurstCreditConfig.of(10.0, 50.0, 100.0, 20.0);
        QuotaBurstCreditBucket bucket = new QuotaBurstCreditBucket(cfg, clock::get);

        // First 10 requests use baseline tokens
        for (int i = 0; i < 10; i++) {
            assertEquals(CreditAcquireResult.ACCEPTED_BASELINE, bucket.acquireWithDetail(1.0));
        }
        // Next 20 requests spend accumulated burst credits
        for (int i = 0; i < 20; i++) {
            assertEquals(CreditAcquireResult.ACCEPTED_BURST_CREDIT, bucket.acquireWithDetail(1.0));
        }
        // Credits depleted -> rejected immediately
        assertEquals(CreditAcquireResult.REJECTED, bucket.acquireWithDetail(1.0));
        assertTrue(bucket.snapshot().isCreditDepleted());

        // Advance 500ms -> falls back to baseline rate (5 tokens refilled)
        clock.addAndGet(Duration.ofMillis(500).toNanos());
        for (int i = 0; i < 5; i++) {
            assertEquals(CreditAcquireResult.ACCEPTED_BASELINE, bucket.acquireWithDetail(1.0));
        }
        assertEquals(CreditAcquireResult.REJECTED, bucket.acquireWithDetail(1.0));
    }

    @Test
    void idlePeriodAccruesCreditsUpToMaxBalance() {
        AtomicLong clock = new AtomicLong(0L);
        BurstCreditConfig cfg = BurstCreditConfig.of(10.0, 60.0, 50.0, 0.0);
        QuotaBurstCreditBucket bucket = new QuotaBurstCreditBucket(cfg, clock::get);

        assertEquals(0.0, bucket.currentCreditBalance(), 1e-9);

        // 3 seconds idle -> baseline already full (10), so 30 credits accrued
        clock.addAndGet(Duration.ofSeconds(3).toNanos());
        assertEquals(30.0, bucket.currentCreditBalance(), 1e-6);

        // Another 10 seconds idle -> capped at maxCreditBalance (50)
        clock.addAndGet(Duration.ofSeconds(10).toNanos());
        CreditBucketSnapshot snap = bucket.snapshot();
        assertEquals(50.0, snap.creditBalance(), 1e-6);
        assertEquals(50.0, snap.totalCreditsEarned(), 1e-6);
    }

    @Test
    void burstRateCapLimitsInstantaneousSpikeEvenWithLargeCreditBalance() {
        AtomicLong clock = new AtomicLong(0L);
        // baseline 10/s, burst cap 25/s, max credit 500, initial credit 500
        BurstCreditConfig cfg = BurstCreditConfig.of(10.0, 25.0, 500.0, 500.0);
        QuotaBurstCreditBucket bucket = new QuotaBurstCreditBucket(cfg, clock::get);

        int accepted = 0;
        for (int i = 0; i < 40; i++) {
            if (bucket.tryAcquire()) {
                accepted++;
            }
        }
        // Capped at burstRatePerSecond (25) even though 500 credits are available
        assertEquals(25, accepted);
        assertEquals(485.0, bucket.currentCreditBalance(), 1e-6);
    }

    @Test
    void validatesConfigurationAndCostArguments() {
        assertThrows(IllegalArgumentException.class, () -> BurstCreditConfig.of(0.0, 10.0, 50.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> BurstCreditConfig.of(20.0, 10.0, 50.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> BurstCreditConfig.of(10.0, 20.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> BurstCreditConfig.of(10.0, 20.0, 50.0, 60.0));
        assertThrows(IllegalArgumentException.class, () -> new BurstCreditConfig(10.0, 20.0, 50.0, 0.0, 0.5));

        QuotaBurstCreditBucket bucket = new QuotaBurstCreditBucket(BurstCreditConfig.of(10.0, 20.0, 50.0, 10.0));
        assertThrows(IllegalArgumentException.class, () -> bucket.tryAcquire(0.0));
        assertThrows(IllegalArgumentException.class, () -> bucket.tryAcquire(-1.0));
    }

    @Test
    void threadSafeUnderConcurrentBurstTraffic() throws InterruptedException {
        AtomicLong fixedClock = new AtomicLong(0L);
        // baseline 10 + initialCredit 30 = 40 total allowed at t=0 (burst cap 50)
        QuotaBurstCreditBucket bucket = new QuotaBurstCreditBucket(
                BurstCreditConfig.of(10.0, 50.0, 100.0, 30.0),
                fixedClock::get
        );

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger ok = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int j = 0; j < 20; j++) {
                        if (bucket.tryAcquire()) {
                            ok.incrementAndGet();
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertTrue(done.await(5, TimeUnit.SECONDS));
        pool.shutdownNow();

        assertEquals(40, ok.get());
        CreditBucketSnapshot snap = bucket.snapshot();
        assertEquals(10L, snap.baselineAcceptedCount());
        assertEquals(30L, snap.burstAcceptedCount());
        assertEquals(30.0, snap.totalCreditsSpent(), 1e-6);
    }
}
