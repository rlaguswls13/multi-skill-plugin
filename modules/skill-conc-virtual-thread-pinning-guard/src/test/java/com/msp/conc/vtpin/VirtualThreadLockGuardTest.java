package com.msp.conc.vtpin;

import org.junit.jupiter.api.Test;

import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class VirtualThreadLockGuardTest {

    @Test
    void protectsSharedCounterAcrossVirtualThreads() {
        var guard = new VirtualThreadLockGuard();
        int[] counter = {0};
        try (var exec = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 200; i++) {
                exec.submit(() -> guard.runLocked(() -> counter[0]++));
            }
        }
        assertEquals(200, counter[0]);
    }

    @Test
    void isolatesKeyedCriticalSections() {
        var guard = new VirtualThreadLockGuard();
        AtomicInteger a = new AtomicInteger();
        int val = guard.callKeyedLocked("tenant-a", a::incrementAndGet);
        assertEquals(1, val);
        assertEquals(1, guard.trackedKeyCount());
    }

    @Test
    void releasesLockEvenWhenExceptionThrown() {
        var guard = new VirtualThreadLockGuard();
        assertThrows(IllegalStateException.class, () -> guard.runLocked(() -> {
            throw new IllegalStateException("boom");
        }));
        assertEquals("recovered", guard.callLocked(() -> "recovered"));
    }
}
