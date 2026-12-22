package com.msp.conc.multilock;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OrderedMultiLockAcquirerTest {

    @Test
    void preventsDeadlockUnderOppositeOrderConcurrentTransfers() throws Exception {
        var acquirer = new OrderedMultiLockAcquirer();
        int[] acctA = {1000};
        int[] acctB = {1000};

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 100; i++) {
            final boolean forward = (i % 2 == 0);
            pool.submit(() -> {
                try {
                    start.await();
                    List<String> keys = forward ? List.of("acct-A", "acct-B") : List.of("acct-B", "acct-A");
                    acquirer.withLocks(keys, () -> {
                        if (forward) {
                            acctA[0] -= 10;
                            acctB[0] += 10;
                        } else {
                            acctB[0] -= 10;
                            acctA[0] += 10;
                        }
                        return null;
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        assertEquals(2000, acctA[0] + acctB[0]);
    }

    @Test
    void deduplicatesAndSortsKeysInCanonicalOrder() {
        var acquirer = new OrderedMultiLockAcquirer();
        try (var h = acquirer.acquireAll(List.of("z", "a", "m", "a"))) {
            assertEquals(List.of("a", "m", "z"), h.acquiredKeys());
        }
    }

    @Test
    void rejectsNullKeyInCollection() {
        var acquirer = new OrderedMultiLockAcquirer();
        assertThrows(NullPointerException.class, () -> acquirer.acquireAll(java.util.Arrays.asList("a", null)));
    }
}
