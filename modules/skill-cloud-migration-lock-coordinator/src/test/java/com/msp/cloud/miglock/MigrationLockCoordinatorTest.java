package com.msp.cloud.miglock;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationLockCoordinatorTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void enforcesSingleHolderAndOwnerCheckedRelease() {
        var now = new AtomicReference<>(Instant.parse("2026-12-01T00:00:00Z"));
        var coord = new MigrationLockCoordinator(mutableClock(now));

        var lease = coord.tryAcquire("pod-a", Duration.ofSeconds(30)).orElseThrow();
        assertTrue(coord.tryAcquire("pod-b", Duration.ofSeconds(30)).isEmpty());
        assertFalse(coord.release("pod-b", lease.fencingToken()));
        assertTrue(coord.release("pod-a", lease.fencingToken()));
        assertTrue(coord.tryAcquire("pod-b", Duration.ofSeconds(30)).isPresent());
    }

    @Test
    void allowsTakeoverAfterLeaseExpirationWithHigherFencingToken() {
        var now = new AtomicReference<>(Instant.parse("2026-12-01T00:00:00Z"));
        var coord = new MigrationLockCoordinator(mutableClock(now));

        var l1 = coord.tryAcquire("pod-a", Duration.ofSeconds(10)).orElseThrow();
        now.set(now.get().plusSeconds(11));
        var l2 = coord.tryAcquire("pod-b", Duration.ofSeconds(10)).orElseThrow();
        assertTrue(l2.fencingToken() > l1.fencingToken());
        assertEquals("pod-b", coord.currentLease().orElseThrow().ownerId());
    }

    @Test
    void renewsActiveLeaseBeforeExpiry() {
        var now = new AtomicReference<>(Instant.parse("2026-12-01T00:00:00Z"));
        var coord = new MigrationLockCoordinator(mutableClock(now));
        var l1 = coord.tryAcquire("pod-a", Duration.ofSeconds(10)).orElseThrow();
        now.set(now.get().plusSeconds(8));
        assertTrue(coord.renew("pod-a", l1.fencingToken(), Duration.ofSeconds(15)));
        now.set(now.get().plusSeconds(10));
        assertTrue(coord.currentLease().isPresent());
    }
}
