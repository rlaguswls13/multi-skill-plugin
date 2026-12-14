package com.msp.cloud.swim;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SwimClusterMembershipTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void tracksAlivePeersAndSnapshot() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        SwimClusterMembership swim = new SwimClusterMembership("n1", "10.0.0.1:7946", Duration.ofSeconds(10), mutableClock(now));
        swim.join("n2", "10.0.0.2:7946");

        assertEquals(2, swim.aliveMembers().size());
        assertEquals(SwimClusterMembership.MemberState.ALIVE, swim.member("n2").state());
    }

    @Test
    void transitionsSuspectToDeadAfterSuspicionTimeout() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        SwimClusterMembership swim = new SwimClusterMembership("n1", "10.0.0.1:7946", Duration.ofSeconds(10), mutableClock(now));
        swim.join("n2", "10.0.0.2:7946");

        swim.markSuspect("n2");
        assertEquals(SwimClusterMembership.MemberState.SUSPECT, swim.member("n2").state());

        now.set(now.get().plusSeconds(5));
        assertTrue(swim.expireSuspects().isEmpty());

        now.set(now.get().plusSeconds(6));
        List<SwimClusterMembership.MemberView> dead = swim.expireSuspects();
        assertEquals(1, dead.size());
        assertEquals("n2", dead.get(0).nodeId());
        assertEquals(SwimClusterMembership.MemberState.DEAD, swim.member("n2").state());
    }

    @Test
    void selfRefutesSuspicionByBumpingIncarnation() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        SwimClusterMembership swim = new SwimClusterMembership("n1", "10.0.0.1:7946", Duration.ofSeconds(10), mutableClock(now));

        SwimClusterMembership.MemberView refuted = swim.markSuspect("n1");
        assertEquals(SwimClusterMembership.MemberState.ALIVE, refuted.state());
        assertEquals(2L, refuted.incarnation());
    }

    @Test
    void mergesGossipWithIncarnationAndStatePrecedence() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        SwimClusterMembership swim = new SwimClusterMembership("n1", "10.0.0.1:7946", Duration.ofSeconds(10), mutableClock(now));
        swim.join("n2", "10.0.0.2:7946"); // inc 1 ALIVE

        // Same incarnation SUSPECT overrides ALIVE
        int applied1 = swim.mergeGossip(List.of(
                new SwimClusterMembership.MemberView("n2", "10.0.0.2:7946", SwimClusterMembership.MemberState.SUSPECT, 1L, now.get())
        ));
        assertEquals(1, applied1);
        assertEquals(SwimClusterMembership.MemberState.SUSPECT, swim.member("n2").state());

        // Higher incarnation ALIVE overrides SUSPECT
        int applied2 = swim.mergeGossip(List.of(
                new SwimClusterMembership.MemberView("n2", "10.0.0.2:7946", SwimClusterMembership.MemberState.ALIVE, 2L, now.get())
        ));
        assertEquals(1, applied2);
        assertEquals(SwimClusterMembership.MemberState.ALIVE, swim.member("n2").state());
        assertEquals(2L, swim.member("n2").incarnation());
    }

    @Test
    void gossipSuspectingLocalNodeTriggersSelfRefutation() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        SwimClusterMembership swim = new SwimClusterMembership("n1", "10.0.0.1:7946", Duration.ofSeconds(10), mutableClock(now));

        int changed = swim.mergeGossip(List.of(
                new SwimClusterMembership.MemberView("n1", "10.0.0.1:7946", SwimClusterMembership.MemberState.SUSPECT, 3L, now.get())
        ));
        assertEquals(1, changed);
        assertEquals(SwimClusterMembership.MemberState.ALIVE, swim.member("n1").state());
        assertEquals(4L, swim.member("n1").incarnation());
    }
}
