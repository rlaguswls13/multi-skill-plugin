package com.msp.conc.tpbulkhead;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ThreadPoolBulkheadTest {

    @Test
    void runsTasksOnNamedBulkheadThreads() throws Exception {
        try (var bh = new ThreadPoolBulkhead("billing", 2, 4)) {
            String threadName = bh.submit(() -> Thread.currentThread().getName()).get(2, TimeUnit.SECONDS);
            assertTrue(threadName.startsWith("bulkhead-billing-"));
            assertEquals(1, bh.submittedCount());
        }
    }

    @Test
    void rejectsWhenThreadsAndQueueAreFull() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (var bh = new ThreadPoolBulkhead("small", 1, 1)) {
            bh.submit(() -> {
                started.countDown();
                try { release.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
                return 1;
            });
            assertTrue(started.await(2, TimeUnit.SECONDS));
            bh.submit(() -> 2); // occupies the 1 queue slot
            assertThrows(ThreadPoolBulkhead.BulkheadRejectedException.class, () -> bh.submit(() -> 3));
            assertEquals(1, bh.rejectedCount());
            release.countDown();
        }
    }

    @Test
    void rejectsInvalidCapacities() {
        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolBulkhead("x", 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolBulkhead("x", 1, 0));
    }
}
