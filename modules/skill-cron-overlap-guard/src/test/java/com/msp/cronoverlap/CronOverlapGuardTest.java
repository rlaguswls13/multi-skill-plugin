package com.msp.cronoverlap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CronOverlapGuardTest {

    @Test
    @DisplayName("Normal execution executes task and records statistics")
    void testNormalExecution() {
        CronOverlapGuard guard = CronOverlapGuard.of("daily-settlement");
        AtomicBoolean ran = new AtomicBoolean(false);

        ExecutionResult<Void> res = guard.run(() -> ran.set(true));
        assertTrue(res.wasExecuted());
        assertTrue(ran.get());
        assertEquals(1, guard.executedCount());
        assertEquals(0, guard.skippedCount());
    }

    @Test
    @DisplayName("Concurrent execution is skipped while previous task is running")
    void testOverlapSkip() throws Exception {
        CronOverlapGuard guard = CronOverlapGuard.of("hourly-sync");

        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(1);

        Thread longRunningTask = new Thread(() -> {
            guard.run(() -> {
                startLatch.countDown();
                try {
                    finishLatch.await();
                } catch (InterruptedException ignored) {}
            });
        });

        longRunningTask.start();
        startLatch.await(); // ensure 1st task is running

        assertTrue(guard.isRunning());

        // 2nd execution attempt during 1st running
        ExecutionResult<String> res2 = guard.call(() -> "Second task");
        assertTrue(res2.wasSkipped());
        assertEquals(1, guard.skippedCount());

        // Release 1st task
        finishLatch.countDown();
        longRunningTask.join();

        assertFalse(guard.isRunning());
        assertEquals(1, guard.executedCount());
        assertEquals(1, guard.skippedCount());
    }

    @Test
    @DisplayName("Callable execution returns value, optionalValue, taskName, and non-negative duration")
    void testCallableReturnsValueAndMetadata() {
        CronOverlapGuard guard = CronOverlapGuard.of("invoice-export");
        ExecutionResult<Integer> result = guard.call(() -> 42);

        assertEquals("invoice-export", guard.taskName());
        assertTrue(result.wasExecuted());
        assertFalse(result.wasSkipped());
        assertEquals(ExecutionStatus.EXECUTED, result.status());
        assertEquals(42, result.value());
        assertEquals(42, result.optionalValue().orElseThrow());
        assertNull(result.error());
        assertFalse(result.duration().isNegative());
        assertFalse(guard.isRunning());
    }

    @Test
    @DisplayName("Task throwing exception captures error and releases lock for next run")
    void testExceptionReleasesLockAndCapturesError() {
        CronOverlapGuard guard = CronOverlapGuard.of("flaky-job");
        IllegalStateException failure = new IllegalStateException("DB timeout");

        ExecutionResult<String> failed = guard.call(() -> {
            throw failure;
        });

        assertTrue(failed.wasExecuted());
        assertNull(failed.value());
        assertTrue(failed.optionalValue().isEmpty());
        assertSame(failure, failed.error());
        assertFalse(guard.isRunning());
        assertEquals(1, guard.executedCount());

        ExecutionResult<String> recovered = guard.call(() -> "recovered");
        assertTrue(recovered.wasExecuted());
        assertNull(recovered.error());
        assertEquals("recovered", recovered.value());
        assertEquals(2, guard.executedCount());
    }

    @Test
    @DisplayName("Null taskName or null task arguments throw NullPointerException")
    void testNullArgumentsRejected() {
        assertThrows(NullPointerException.class, () -> CronOverlapGuard.of(null));
        assertThrows(NullPointerException.class, () -> new CronOverlapGuard(null));

        CronOverlapGuard guard = CronOverlapGuard.of("null-check");
        assertThrows(NullPointerException.class, () -> guard.run(null));
        assertThrows(NullPointerException.class, () -> guard.call(null));
        assertEquals(0, guard.executedCount());
        assertEquals(0, guard.skippedCount());
    }

    @Test
    @DisplayName("Multiple overlapping calls increment skippedCount with ZERO duration and sequential runs succeed")
    void testMultipleSkipsAndSequentialRuns() throws Exception {
        CronOverlapGuard guard = CronOverlapGuard.of("multi-skip");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger counter = new AtomicInteger();

        Thread worker = new Thread(() -> guard.run(() -> {
            counter.incrementAndGet();
            started.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }));
        worker.start();
        assertTrue(started.await(5, TimeUnit.SECONDS));

        for (int i = 0; i < 3; i++) {
            ExecutionResult<String> skipped = guard.call(() -> "never");
            assertTrue(skipped.wasSkipped());
            assertFalse(skipped.wasExecuted());
            assertEquals(Duration.ZERO, skipped.duration());
            assertTrue(skipped.optionalValue().isEmpty());
            assertNull(skipped.error());
        }

        release.countDown();
        worker.join(5000);

        guard.run(counter::incrementAndGet);
        assertEquals(2, counter.get());
        assertEquals(2, guard.executedCount());
        assertEquals(3, guard.skippedCount());
    }
}
