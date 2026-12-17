package com.msp.obs.allocrate;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AllocationRateTrackerTest {

    @Test
    void computesAllocationBytesAndMegabytesPerSecond() {
        AtomicLong nanos = new AtomicLong(0L);
        var tracker = new AllocationRateTracker(Duration.ofSeconds(2), nanos::get);

        tracker.recordAllocatedBytes(1024 * 1024);
        nanos.addAndGet(Duration.ofSeconds(1).toNanos());
        tracker.recordAllocatedBytes(1024 * 1024);

        var snap = tracker.snapshot();
        assertEquals(2 * 1024 * 1024L, snap.bytesInWindow());
        assertEquals(1.0, snap.megabytesPerSecond(), 1e-9);
    }

    @Test
    void expiresSamplesOutsideWindow() {
        AtomicLong nanos = new AtomicLong(0L);
        var tracker = new AllocationRateTracker(Duration.ofSeconds(1), nanos::get);
        tracker.recordAllocatedBytes(500);
        nanos.addAndGet(Duration.ofSeconds(2).toNanos());
        assertEquals(0L, tracker.snapshot().bytesInWindow());
    }

    @Test
    void rejectsNegativeBytes() {
        var tracker = new AllocationRateTracker(Duration.ofSeconds(1));
        assertThrows(IllegalArgumentException.class, () -> tracker.recordAllocatedBytes(-1));
    }
}
