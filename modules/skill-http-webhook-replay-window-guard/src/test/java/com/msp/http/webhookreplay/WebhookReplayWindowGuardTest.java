package com.msp.http.webhookreplay;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class WebhookReplayWindowGuardTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void acceptsFreshDeliveryAndRejectsImmediateReplay() {
        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        WebhookReplayWindowGuard guard = new WebhookReplayWindowGuard(
                Duration.ofMinutes(5),
                Clock.fixed(now, ZoneOffset.UTC)
        );

        assertTrue(guard.isFreshAndRecord("evt_1001", now.minusSeconds(30)));
        assertEquals(1, guard.activeCacheSize());

        ReplayCheckResult replay = guard.checkAndRecord("evt_1001", now.minusSeconds(25));
        assertFalse(replay.accepted());
        assertEquals(ReplayCheckStatus.REJECTED_REPLAY_DUPLICATE, replay.status());
    }

    @Test
    void rejectsTimestampsOutsidePastAndFutureToleranceWindow() {
        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        WebhookReplayWindowGuard guard = new WebhookReplayWindowGuard(
                Duration.ofMinutes(5),
                Clock.fixed(now, ZoneOffset.UTC)
        );

        ReplayCheckResult tooOld = guard.checkAndRecord("evt_old", now.minusSeconds(301));
        assertFalse(tooOld.accepted());
        assertEquals(ReplayCheckStatus.REJECTED_TIMESTAMP_TOO_OLD, tooOld.status());

        ReplayCheckResult tooFuture = guard.checkAndRecord("evt_future", now.plusSeconds(301));
        assertFalse(tooFuture.accepted());
        assertEquals(ReplayCheckStatus.REJECTED_TIMESTAMP_IN_FUTURE, tooFuture.status());

        // Exact boundaries (+/- 300s) are accepted
        assertTrue(guard.isFreshAndRecord("evt_exact_past", now.minusSeconds(300)));
        assertTrue(guard.isFreshAndRecord("evt_exact_future", now.plusSeconds(300)));
    }

    @Test
    void expiresEntriesAfterTtlWithAdvancingClock() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-01T10:00:00Z"));
        WebhookReplayWindowGuard guard = new WebhookReplayWindowGuard(
                Duration.ofMinutes(5),
                Duration.ofMinutes(10),
                100,
                clock
        );

        assertTrue(guard.isFreshAndRecord("evt_ttl", clock.instant()));
        assertFalse(guard.isFreshAndRecord("evt_ttl", clock.instant()));

        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        assertEquals(1, guard.purgeExpired());
        assertEquals(0, guard.activeCacheSize());
        assertTrue(guard.isFreshAndRecord("evt_ttl", clock.instant()));
    }

    @Test
    void enforcesBoundedMaxEntriesEvictingOldest() {
        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        WebhookReplayWindowGuard guard = new WebhookReplayWindowGuard(
                Duration.ofMinutes(5),
                Duration.ofMinutes(10),
                3,
                Clock.fixed(now, ZoneOffset.UTC)
        );

        assertTrue(guard.isFreshAndRecord("id-1", now));
        assertTrue(guard.isFreshAndRecord("id-2", now));
        assertTrue(guard.isFreshAndRecord("id-3", now));
        assertEquals(3, guard.activeCacheSize());

        // Inserting 4th evicts oldest ("id-1")
        assertTrue(guard.isFreshAndRecord("id-4", now));
        assertEquals(3, guard.activeCacheSize());
        assertFalse(guard.isFreshAndRecord("id-2", now));
        assertTrue(guard.isFreshAndRecord("id-1", now));
    }

    @Test
    void rejectsInvalidInputsAndConfiguration() {
        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        WebhookReplayWindowGuard guard = new WebhookReplayWindowGuard(
                Duration.ofMinutes(5),
                Clock.fixed(now, ZoneOffset.UTC)
        );

        assertEquals(ReplayCheckStatus.REJECTED_INVALID_INPUT, guard.checkAndRecord("   ", now).status());
        assertEquals(ReplayCheckStatus.REJECTED_INVALID_INPUT, guard.checkAndRecord(null, now).status());
        assertEquals(ReplayCheckStatus.REJECTED_INVALID_INPUT, guard.checkAndRecord("evt_1", (Instant) null).status());

        assertThrows(IllegalArgumentException.class, () ->
                new WebhookReplayWindowGuard(Duration.ofSeconds(-1), Duration.ofMinutes(1), 10, Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class, () ->
                new WebhookReplayWindowGuard(Duration.ofMinutes(1), Duration.ZERO, 10, Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class, () ->
                new WebhookReplayWindowGuard(Duration.ofMinutes(1), Duration.ofMinutes(2), 0, Clock.systemUTC()));
    }

    @Test
    void concurrentDuplicateCheckAcceptsExactlyOnce() throws Exception {
        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        WebhookReplayWindowGuard guard = new WebhookReplayWindowGuard(
                Duration.ofMinutes(5),
                Clock.fixed(now, ZoneOffset.UTC)
        );

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger acceptedCount = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    if (guard.isFreshAndRecord("evt_race", now.getEpochSecond())) {
                        acceptedCount.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
        pool.shutdownNow();

        assertEquals(1, acceptedCount.get());
    }
}
