package com.msp.conc.deadlockwatch;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ThreadDeadlockWatcherTest {

    @Test
    void triggersAlertCallbackWhenDeadlockReported() {
        AtomicInteger alerts = new AtomicInteger();
        var watcher = new ThreadDeadlockWatcher(() -> new long[]{11L, 22L});
        var report = watcher.scanAndNotify(r -> alerts.incrementAndGet());
        assertTrue(report.deadlockDetected());
        assertEquals(List.of(11L, 22L), report.threadIds());
        assertEquals(1, alerts.get());
    }

    @Test
    void doesNotAlertWhenHealthy() {
        AtomicInteger alerts = new AtomicInteger();
        var watcher = new ThreadDeadlockWatcher(() -> null);
        var report = watcher.scanAndNotify(r -> alerts.incrementAndGet());
        assertFalse(report.deadlockDetected());
        assertEquals(0, alerts.get());
    }

    @Test
    void jvmDefaultScanRunsSafelyWithoutDeadlock() {
        assertFalse(ThreadDeadlockWatcher.jvmDefault().scanOnce().deadlockDetected());
    }
}
