package com.msp.cloud.leaderelection;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class LeaderElectionManagerTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void electsSingleLeaderAndBlocksContenders() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        LeaderElectionManager mgr = new LeaderElectionManager(new LeaderElectionManager.InMemoryLeaseStore(), mutableClock(now));

        Optional<LeaderElectionManager.Lease> l1 = mgr.tryAcquire("cron-master", "node-A", Duration.ofSeconds(15));
        Optional<LeaderElectionManager.Lease> l2 = mgr.tryAcquire("cron-master", "node-B", Duration.ofSeconds(15));

        assertTrue(l1.isPresent());
        assertTrue(l2.isEmpty());
        assertEquals("node-A", l1.get().leaderId());
        assertEquals(1L, l1.get().fencingToken());
    }

    @Test
    void renewsLeaseKeepingSameFencingToken() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        LeaderElectionManager mgr = new LeaderElectionManager(new LeaderElectionManager.InMemoryLeaseStore(), mutableClock(now));

        LeaderElectionManager.Lease lease = mgr.tryAcquire("job", "node-A", Duration.ofSeconds(10)).orElseThrow();
        now.set(now.get().plusSeconds(6));

        LeaderElectionManager.Lease renewed = mgr.renew("job", "node-A", lease.fencingToken(), Duration.ofSeconds(10)).orElseThrow();
        assertEquals(lease.fencingToken(), renewed.fencingToken());
        assertEquals(Instant.parse("2026-01-01T00:00:16Z"), renewed.expiresAt());
    }

    @Test
    void takeoverAfterExpiryIncrementsFencingToken() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        LeaderElectionManager mgr = new LeaderElectionManager(new LeaderElectionManager.InMemoryLeaseStore(), mutableClock(now));

        LeaderElectionManager.Lease l1 = mgr.tryAcquire("shard-0", "node-A", Duration.ofSeconds(10)).orElseThrow();
        now.set(now.get().plusSeconds(11));

        LeaderElectionManager.Lease l2 = mgr.tryAcquire("shard-0", "node-B", Duration.ofSeconds(10)).orElseThrow();
        assertEquals("node-B", l2.leaderId());
        assertTrue(l2.fencingToken() > l1.fencingToken());
        assertFalse(mgr.isValidFencingToken("shard-0", l1.fencingToken()));
        assertTrue(mgr.isValidFencingToken("shard-0", l2.fencingToken()));
    }

    @Test
    void voluntaryStepDownAllowsImmediateTakeover() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        LeaderElectionManager mgr = new LeaderElectionManager(new LeaderElectionManager.InMemoryLeaseStore(), mutableClock(now));

        LeaderElectionManager.Lease l1 = mgr.tryAcquire("scheduler", "node-A", Duration.ofSeconds(60)).orElseThrow();
        assertFalse(mgr.stepDown("scheduler", "node-B", l1.fencingToken()));
        assertTrue(mgr.stepDown("scheduler", "node-A", l1.fencingToken()));
        assertTrue(mgr.currentLeader("scheduler").isEmpty());

        LeaderElectionManager.Lease l2 = mgr.tryAcquire("scheduler", "node-B", Duration.ofSeconds(60)).orElseThrow();
        assertEquals("node-B", l2.leaderId());
        assertTrue(l2.fencingToken() > l1.fencingToken());
    }

    @Test
    void rejectsNonPositiveLeaseDuration() {
        LeaderElectionManager mgr = new LeaderElectionManager();
        assertThrows(IllegalArgumentException.class, () ->
                mgr.tryAcquire("res", "node-A", Duration.ZERO));
    }
}
