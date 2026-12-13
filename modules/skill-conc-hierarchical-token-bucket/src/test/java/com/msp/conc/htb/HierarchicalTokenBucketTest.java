package com.msp.conc.htb;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class HierarchicalTokenBucketTest {

    @Test
    void childConsumesGuaranteedTokensFirstThenBorrowsUpToCeiling() {
        AtomicLong clock = new AtomicLong(0L);
        HierarchicalTokenBucket htb = new HierarchicalTokenBucket(
                HtbNodeConfig.root("root", 100.0, 100.0),
                clock::get
        );
        htb.addChild("root", new HtbNodeConfig("tenant-a", 40.0, 80.0, 40.0, 80.0));
        htb.addChild("root", new HtbNodeConfig("tenant-b", 40.0, 80.0, 40.0, 80.0));

        // Tenant A consumes its 40 guaranteed tokens
        assertEquals(HtbAcquireResult.ACCEPTED_GUARANTEED, htb.acquireWithDetail("tenant-a", 40.0));

        // Tenant A borrows 40 more from root (reaching tenant-a's ceiling of 80)
        assertEquals(HtbAcquireResult.ACCEPTED_BORROWED, htb.acquireWithDetail("tenant-a", 40.0));

        // Tenant A tries 1 more -> rejected by its own ceiling (80)
        assertEquals(HtbAcquireResult.REJECTED_CEILING, htb.acquireWithDetail("tenant-a", 1.0));

        // Root has 20 left; Tenant B can still acquire 20 from guaranteed, but 21 exceeds root ceiling
        assertEquals(HtbAcquireResult.REJECTED_CEILING, htb.acquireWithDetail("tenant-b", 21.0));
        assertEquals(HtbAcquireResult.ACCEPTED_GUARANTEED, htb.acquireWithDetail("tenant-b", 20.0));

        HtbSnapshot snapA = htb.snapshot("tenant-a");
        assertEquals(1L, snapA.acceptedGuaranteedCount());
        assertEquals(1L, snapA.acceptedBorrowedCount());
        assertEquals(1L, snapA.rejectedCount());
    }

    @Test
    void tokensRefillDeterministicallyWithInjectableNanoClock() {
        AtomicLong clock = new AtomicLong(0L);
        HierarchicalTokenBucket htb = new HierarchicalTokenBucket(
                HtbNodeConfig.root("root", 50.0, 50.0),
                clock::get
        );
        htb.addChild("root", HtbNodeConfig.of("api", 20.0, 50.0, 20.0));

        // Drain all 20
        assertTrue(htb.tryAcquire("api", 20.0));
        assertFalse(htb.tryAcquire("api", 1.0));

        // Advance 500ms -> refills 10 guaranteed and 25 ceiling tokens (capped at burst 20)
        clock.addAndGet(Duration.ofMillis(500).toNanos());
        assertEquals(HtbAcquireResult.ACCEPTED_GUARANTEED, htb.acquireWithDetail("api", 10.0));
        assertEquals(HtbAcquireResult.ACCEPTED_BORROWED, htb.acquireWithDetail("api", 10.0));
        assertFalse(htb.tryAcquire("api", 1.0));
    }

    @Test
    void multiLevelHierarchyEnforcesParentAndRootCeilings() {
        AtomicLong clock = new AtomicLong(0L);
        HierarchicalTokenBucket htb = new HierarchicalTokenBucket(
                HtbNodeConfig.root("global", 100.0, 100.0),
                clock::get
        );
        htb.addChild("global", new HtbNodeConfig("region-kr", 60.0, 70.0, 60.0, 70.0));
        htb.addChild("region-kr", new HtbNodeConfig("svc-checkout", 30.0, 70.0, 30.0, 70.0));

        assertEquals(HtbAcquireResult.ACCEPTED_GUARANTEED, htb.acquireWithDetail("svc-checkout", 30.0));
        assertEquals(HtbAcquireResult.ACCEPTED_BORROWED, htb.acquireWithDetail("svc-checkout", 40.0));
        // Region ceiling (70) is now exhausted even though global still has 30
        assertEquals(HtbAcquireResult.REJECTED_CEILING, htb.acquireWithDetail("svc-checkout", 1.0));

        Map<String, HtbSnapshot> all = htb.allSnapshots();
        assertEquals(3, all.size());
        assertEquals(30.0, all.get("global").ceilingTokens(), 1e-6);
        assertEquals(0.0, all.get("region-kr").ceilingTokens(), 1e-6);
    }

    @Test
    void invalidConfigsAndUnknownNodesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> HtbNodeConfig.of("", 10, 20, 10));
        assertThrows(IllegalArgumentException.class, () -> HtbNodeConfig.of("a", 30, 20, 10));
        assertThrows(IllegalArgumentException.class, () -> new HtbNodeConfig("a", 10, 20, 30, 20));

        HierarchicalTokenBucket htb = new HierarchicalTokenBucket(HtbNodeConfig.root("root", 10, 10));
        assertThrows(IllegalArgumentException.class, () -> htb.addChild("missing", HtbNodeConfig.of("c", 5, 10, 5)));
        assertThrows(IllegalArgumentException.class, () -> htb.tryAcquire("missing", 1.0));
        assertThrows(IllegalArgumentException.class, () -> htb.tryAcquire("root", 0.0));
        assertThrows(IllegalArgumentException.class, () -> htb.removeLeaf("root"));

        htb.addChild("root", HtbNodeConfig.of("leaf", 5, 10, 5));
        assertTrue(htb.containsNode("leaf"));
        assertTrue(htb.removeLeaf("leaf"));
        assertFalse(htb.containsNode("leaf"));
    }

    @Test
    void concurrentAcquisitionsRespectGlobalRootLimit() throws InterruptedException {
        AtomicLong fixedClock = new AtomicLong(0L);
        HierarchicalTokenBucket htb = new HierarchicalTokenBucket(
                HtbNodeConfig.root("root", 50.0, 50.0),
                fixedClock::get
        );
        htb.addChild("root", new HtbNodeConfig("t1", 25.0, 50.0, 25.0, 50.0));
        htb.addChild("root", new HtbNodeConfig("t2", 25.0, 50.0, 25.0, 50.0));

        int threads = 8;
        int attemptsPerThread = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger accepted = new AtomicInteger();

        for (int t = 0; t < threads; t++) {
            String node = (t % 2 == 0) ? "t1" : "t2";
            pool.submit(() -> {
                try {
                    start.await();
                    for (int i = 0; i < attemptsPerThread; i++) {
                        if (htb.tryAcquire(node, 1.0)) {
                            accepted.incrementAndGet();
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

        assertEquals(50, accepted.get());
        assertEquals(0.0, htb.snapshot("root").ceilingTokens(), 1e-6);
    }
}
