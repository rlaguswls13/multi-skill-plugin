package com.msp.test.threadleak;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThreadLeakDetectorTest {

    @Test
    void reportsNoLeaksForCleanExecution() {
        var report = ThreadLeakDetector.defaultDetector().check(() -> {
            int sum = 1 + 1;
            assertTrue(sum == 2);
        });
        assertFalse(report.hasLeaks());
    }

    @Test
    void detectsLeakedNonDaemonThread() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread leaked = new Thread(() -> {
            started.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }, "leaked-worker-test");
        leaked.setDaemon(false);

        try {
            var detector = ThreadLeakDetector.defaultDetector();
            Set<Long> before = detector.snapshotLiveNonDaemonIds();
            leaked.start();
            assertTrue(started.await(3, TimeUnit.SECONDS));

            var report = detector.detectSince(before);
            assertTrue(report.hasLeaks());
            assertTrue(report.leakedThreadNames().contains("leaked-worker-test"));
        } finally {
            release.countDown();
            leaked.join(3000);
        }
    }

    @Test
    void ignoresConfiguredThreadPrefixes() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread bg = new Thread(() -> {
            started.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }, "allowed-bg-1");
        bg.setDaemon(false);

        try {
            var detector = new ThreadLeakDetector(Set.of("allowed-bg-"));
            Set<Long> before = detector.snapshotLiveNonDaemonIds();
            bg.start();
            assertTrue(started.await(3, TimeUnit.SECONDS));
            assertFalse(detector.detectSince(before).hasLeaks());
        } finally {
            release.countDown();
            bg.join(3000);
        }
    }
}
