package com.msp.net.heartbeat;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class KeepaliveHeartbeatTrackerTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId z) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void transitionsAliveToSuspectToDead() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var tracker = new KeepaliveHeartbeatTracker(mutableClock(now), Duration.ofSeconds(10), 2, 4);
        tracker.recordHeartbeat("node-1");

        assertEquals(KeepaliveHeartbeatTracker.PeerStatus.ALIVE, tracker.inspect("node-1").status());

        now.set(now.get().plusSeconds(25));
        assertEquals(KeepaliveHeartbeatTracker.PeerStatus.SUSPECT, tracker.inspect("node-1").status());

        now.set(now.get().plusSeconds(20));
        assertEquals(KeepaliveHeartbeatTracker.PeerStatus.DEAD, tracker.inspect("node-1").status());
        assertEquals(List.of("node-1"), tracker.deadPeers());
    }

    @Test
    void recoversPeerOnFreshHeartbeat() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var tracker = new KeepaliveHeartbeatTracker(mutableClock(now), Duration.ofSeconds(5), 1, 3);
        tracker.recordHeartbeat("n1");
        now.set(now.get().plusSeconds(20));
        assertEquals(KeepaliveHeartbeatTracker.PeerStatus.DEAD, tracker.inspect("n1").status());

        tracker.recordHeartbeat("n1");
        assertEquals(KeepaliveHeartbeatTracker.PeerStatus.ALIVE, tracker.inspect("n1").status());
    }

    @Test
    void validatesConfigurationAndUnknownPeer() {
        assertThrows(IllegalArgumentException.class,
                () -> new KeepaliveHeartbeatTracker(Clock.systemUTC(), Duration.ofSeconds(5), 3, 2));
        var tracker = new KeepaliveHeartbeatTracker(Clock.systemUTC(), Duration.ofSeconds(5), 1, 2);
        assertThrows(IllegalArgumentException.class, () -> tracker.inspect("missing"));
    }
}
