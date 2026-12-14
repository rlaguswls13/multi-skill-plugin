package com.msp.test.awaitility;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AwaitilityGuardTest {

    @Test
    void succeedsWhenConditionTurnsTrue() {
        AtomicInteger counter = new AtomicInteger();
        AtomicLong fakeNanos = new AtomicLong(0);

        AwaitilityGuard.await("counter>=3")
                .atMost(Duration.ofMillis(500))
                .pollInterval(Duration.ofMillis(10))
                .withClockAndSleeper(fakeNanos::get, d -> fakeNanos.addAndGet(d.toNanos()))
                .until(() -> counter.incrementAndGet() >= 3);

        assertEquals(3, counter.get());
    }

    @Test
    void untilAssertedRetriesUntilAssertionPasses() {
        AtomicInteger counter = new AtomicInteger();
        AtomicLong fakeNanos = new AtomicLong(0);

        AwaitilityGuard.await("exact-4")
                .atMost(Duration.ofMillis(200))
                .pollInterval(Duration.ofMillis(10))
                .withClockAndSleeper(fakeNanos::get, d -> fakeNanos.addAndGet(d.toNanos()))
                .untilAsserted(() -> assertEquals(4, counter.incrementAndGet()));

        assertEquals(4, counter.get());
    }

    @Test
    void untilNotNullReturnsResolvedValue() {
        AtomicInteger attempts = new AtomicInteger();
        AtomicLong fakeNanos = new AtomicLong(0);

        String value = AwaitilityGuard.await("non-null")
                .atMost(Duration.ofMillis(300))
                .pollInterval(Duration.ofMillis(10))
                .withClockAndSleeper(fakeNanos::get, d -> fakeNanos.addAndGet(d.toNanos()))
                .untilNotNull(() -> attempts.incrementAndGet() < 3 ? null : "READY");

        assertEquals("READY", value);
    }

    @Test
    void appliesExponentialBackoffUpToCap() {
        AtomicLong fakeNanos = new AtomicLong(0);
        List<Long> sleepsMs = new ArrayList<>();
        AtomicInteger tries = new AtomicInteger();

        AwaitilityGuard.await("backoff")
                .atMost(Duration.ofSeconds(1))
                .pollInterval(Duration.ofMillis(10))
                .withBackoff(2.0, Duration.ofMillis(35))
                .withClockAndSleeper(fakeNanos::get, d -> {
                    sleepsMs.add(d.toMillis());
                    fakeNanos.addAndGet(d.toNanos());
                })
                .until(() -> tries.incrementAndGet() >= 5);

        assertEquals(List.of(10L, 20L, 35L, 35L), sleepsMs);
    }

    @Test
    void throwsConditionTimeoutExceptionWithDiagnostics() {
        AtomicLong fakeNanos = new AtomicLong(0);

        AwaitilityGuard.ConditionTimeoutException ex = assertThrows(
                AwaitilityGuard.ConditionTimeoutException.class,
                () -> AwaitilityGuard.await("never-true")
                        .atMost(Duration.ofMillis(50))
                        .pollInterval(Duration.ofMillis(20))
                        .withClockAndSleeper(fakeNanos::get, d -> fakeNanos.addAndGet(d.toNanos()))
                        .until(() -> false)
        );

        assertTrue(ex.getMessage().contains("never-true"));
        assertTrue(ex.attempts() >= 3);
        assertNotNull(ex.getCause());
    }
}
