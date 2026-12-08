package com.msp.test.clockdriver;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class TimeTravelClockTest {

    @Test
    void fixedAtStartsAtExactInstantAndZone() {
        Instant start = Instant.parse("2026-01-15T10:00:00Z");
        TimeTravelClock clock = TimeTravelClock.fixedAt(start);

        assertEquals(start, clock.instant());
        assertEquals(ZoneOffset.UTC, clock.getZone());
        assertEquals(Duration.ZERO, clock.elapsedSinceStart());
    }

    @Test
    void advanceByAndRewindByMoveTimeDeterministically() {
        Instant start = Instant.parse("2026-01-15T10:00:00Z");
        TimeTravelClock clock = TimeTravelClock.fixedAt(start);

        Instant afterAdvance = clock.advanceBy(Duration.ofMinutes(15));
        assertEquals(Instant.parse("2026-01-15T10:15:00Z"), afterAdvance);
        assertEquals(afterAdvance, clock.instant());

        Instant afterRewind = clock.rewindBy(Duration.ofMinutes(5));
        assertEquals(Instant.parse("2026-01-15T10:10:00Z"), afterRewind);
        assertEquals(Duration.ofMinutes(10), clock.elapsedSinceStart());
    }

    @Test
    void setInstantAndResetWorkCorrectly() {
        Instant start = Instant.parse("2026-06-01T00:00:00Z");
        Instant target = Instant.parse("2027-12-31T23:59:59Z");
        TimeTravelClock clock = TimeTravelClock.fixedAt(start);

        assertEquals(target, clock.setInstant(target));
        assertEquals(target, clock.instant());

        assertEquals(start, clock.reset());
        assertEquals(start, clock.instant());
        assertEquals(start, clock.initialInstant());
    }

    @Test
    void tickAndHasReachedSupportDeterministicExpiryChecks() {
        Instant start = Instant.parse("2026-03-01T12:00:00Z");
        Instant ttlDeadline = start.plusSeconds(30);
        TimeTravelClock clock = TimeTravelClock.fixedAt(start);

        clock.tick(Duration.ofSeconds(10));
        assertFalse(clock.hasReached(ttlDeadline));

        clock.tickSeconds(19);
        assertFalse(clock.hasReached(ttlDeadline));

        clock.tickMillis(1000);
        assertTrue(clock.hasReached(ttlDeadline));
        assertEquals(ttlDeadline, clock.instant());
    }

    @Test
    void withZoneSharesUnderlyingInstantWhileForkIsIndependent() {
        Instant start = Instant.parse("2026-05-10T00:00:00Z");
        TimeTravelClock utcClock = TimeTravelClock.fixedAt(start, ZoneOffset.UTC);
        TimeTravelClock seoulClock = utcClock.withZone(ZoneId.of("Asia/Seoul"));
        TimeTravelClock forkedClock = utcClock.fork();

        utcClock.advanceBy(Duration.ofHours(2));

        assertEquals(Instant.parse("2026-05-10T02:00:00Z"), seoulClock.instant());
        assertEquals(LocalDateTime.of(2026, 5, 10, 11, 0, 0), LocalDateTime.now(seoulClock));
        assertEquals(start, forkedClock.instant());
    }

    @Test
    void concurrentAdvancesAreThreadSafeAndAtomic() throws Exception {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        TimeTravelClock clock = TimeTravelClock.fixedAt(start);

        int threads = 8;
        int incrementsPerThread = 500;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                tasks.add(() -> {
                    for (int i = 0; i < incrementsPerThread; i++) {
                        clock.advanceBy(Duration.ofMillis(1));
                    }
                    return null;
                });
            }
            List<Future<Void>> futures = pool.invokeAll(tasks);
            for (Future<Void> f : futures) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }

        long expectedMillis = (long) threads * incrementsPerThread;
        assertEquals(start.plusMillis(expectedMillis), clock.instant());
    }

    @Test
    void invalidInputsThrowExceptions() {
        TimeTravelClock clock = TimeTravelClock.fromEpochMilli(1_000_000L);

        assertThrows(NullPointerException.class, () -> TimeTravelClock.fixedAt(null));
        assertThrows(NullPointerException.class, () -> clock.setInstant(null));
        assertThrows(IllegalArgumentException.class, () -> clock.advanceBy(Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> clock.rewindBy(Duration.ofMillis(-5)));
        assertThrows(IllegalArgumentException.class, () -> clock.tick(Duration.ofNanos(-1)));
        assertThrows(IllegalArgumentException.class, () -> clock.tickSeconds(-2));
        assertThrows(IllegalArgumentException.class, () -> clock.tickMillis(-3));
    }
}
