package com.msp.conc.semabulkhead;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SemaphoreBulkheadTest {

    @Test
    void executesWithinCapacityAndReleasesPermits() {
        var bh = new SemaphoreBulkhead(2, Duration.ZERO);
        assertEquals("ok", bh.execute(() -> "ok"));
        assertEquals(2, bh.availablePermits());
        assertEquals(1, bh.acceptedCount());
        assertEquals(0, bh.rejectedCount());
    }

    @Test
    void rejectsOverflowWhenPermitsExhausted() throws Exception {
        var bh = new SemaphoreBulkhead(1, Duration.ZERO);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread holder = new Thread(() -> bh.execute(() -> {
            entered.countDown();
            try { release.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
            return null;
        }));
        holder.start();
        assertTrue(entered.await(2, TimeUnit.SECONDS));

        assertThrows(SemaphoreBulkhead.BulkheadFullException.class, () -> bh.execute(() -> "overflow"));
        assertEquals(1, bh.rejectedCount());
        release.countDown();
        holder.join(2000);
    }

    @Test
    void validatesConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> new SemaphoreBulkhead(0, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new SemaphoreBulkhead(1, Duration.ofMillis(-1)));
    }
}
