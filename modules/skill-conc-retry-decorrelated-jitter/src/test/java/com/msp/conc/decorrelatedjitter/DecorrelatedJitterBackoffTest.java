package com.msp.conc.decorrelatedjitter;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorrelatedJitterBackoffTest {

    @Test
    void sameSeedProducesIdenticalScheduleAndDifferentSeedDiverges() {
        BackoffConfig config = BackoffConfig.decorrelated(100L, 10_000L);
        List<Long> runA = new DecorrelatedJitterBackoff(config, 42L).previewScheduleMillis(12);
        List<Long> runB = new DecorrelatedJitterBackoff(config, 42L).previewScheduleMillis(12);
        List<Long> runC = new DecorrelatedJitterBackoff(config, 999L).previewScheduleMillis(12);

        assertEquals(runA, runB);
        assertNotEquals(runA, runC);
    }

    @Test
    void decorrelatedJitterRespectsBaseCapAndThreeXUpperBound() {
        long base = 100L;
        long cap = 5_000L;
        DecorrelatedJitterBackoff backoff = new DecorrelatedJitterBackoff(
                BackoffConfig.decorrelated(base, cap), 12345L);
        DecorrelatedJitterBackoff.BackoffSession session = backoff.newSession();

        long prev = base;
        for (int i = 0; i < 50; i++) {
            long delay = session.nextDelayMillis();
            long maxAllowed = Math.min(cap, prev * 3L);
            assertTrue(delay >= base && delay <= maxAllowed,
                    "attempt " + i + ": delay=" + delay + " out of [" + base + ", " + maxAllowed + "]");
            prev = delay;
        }
    }

    @Test
    void fullJitterModeStaysWithinZeroToExponentialCap() {
        long base = 50L;
        long cap = 1_600L;
        DecorrelatedJitterBackoff backoff = new DecorrelatedJitterBackoff(
                BackoffConfig.of(base, cap, JitterStrategy.FULL), 77L);

        for (int attempt = 0; attempt < 20; attempt++) {
            long expectedCap = attempt >= 10 ? cap : Math.min(cap, base * (1L << attempt));
            long delay = backoff.delayForAttemptMillis(attempt);
            assertTrue(delay >= 0L && delay <= expectedCap,
                    "attempt " + attempt + ": delay=" + delay + " exceeds " + expectedCap);
        }
    }

    @Test
    void equalJitterModeStaysWithinHalfCapToFullCap() {
        long base = 100L;
        long cap = 3_200L;
        DecorrelatedJitterBackoff backoff = new DecorrelatedJitterBackoff(
                BackoffConfig.of(base, cap, JitterStrategy.EQUAL), 88L);

        for (int attempt = 0; attempt < 20; attempt++) {
            long expectedCap = attempt >= 10 ? cap : Math.min(cap, base * (1L << attempt));
            long minExpected = expectedCap / 2L;
            long delay = backoff.delayForAttemptMillis(attempt);
            assertTrue(delay >= minExpected && delay <= expectedCap,
                    "attempt " + attempt + ": delay=" + delay + " out of [" + minExpected + ", " + expectedCap + "]");
        }
    }

    @Test
    void sessionTracksAttemptDurationAndResetsCleanly() {
        DecorrelatedJitterBackoff backoff = new DecorrelatedJitterBackoff(
                BackoffConfig.decorrelated(100L, 2_000L), 7L);
        DecorrelatedJitterBackoff.BackoffSession session = backoff.newSession();

        Duration d1 = session.nextDelay();
        Duration d2 = session.nextDelay();
        assertEquals(2, session.attempt());
        assertTrue(d1.toMillis() >= 100L && d2.toMillis() >= 100L);

        session.reset();
        assertEquals(0, session.attempt());
        assertEquals(100L, session.previousDelayMillis());
    }

    @Test
    void overflowProtectionHandlesExtremeAttemptAndCap() {
        BackoffConfig config = BackoffConfig.of(1_000L, Long.MAX_VALUE, JitterStrategy.FULL);
        DecorrelatedJitterBackoff backoff = new DecorrelatedJitterBackoff(config, 1L);
        long delay = backoff.delayForAttemptMillis(100);
        assertTrue(delay >= 0L);

        DecorrelatedJitterBackoff dec = new DecorrelatedJitterBackoff(
                BackoffConfig.decorrelated(1_000L, Long.MAX_VALUE), 1L);
        long decDelay = dec.nextDecorrelatedDelayMillis(Long.MAX_VALUE / 2L);
        assertTrue(decDelay >= 1_000L);
    }

    @Test
    void invalidInputsThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> BackoffConfig.decorrelated(0L, 1000L));
        assertThrows(IllegalArgumentException.class, () -> BackoffConfig.decorrelated(500L, 100L));
        assertThrows(IllegalArgumentException.class,
                () -> new BackoffConfig(100L, 1000L, 1.0, JitterStrategy.DECORRELATED));

        DecorrelatedJitterBackoff backoff = new DecorrelatedJitterBackoff(BackoffConfig.decorrelated(100L, 1000L), 1L);
        assertThrows(IllegalArgumentException.class, () -> backoff.delayForAttemptMillis(-1));
        assertThrows(IllegalArgumentException.class, () -> backoff.nextDecorrelatedDelayMillis(-5L));
        assertThrows(IllegalArgumentException.class, () -> backoff.previewScheduleMillis(-1));
    }
}
