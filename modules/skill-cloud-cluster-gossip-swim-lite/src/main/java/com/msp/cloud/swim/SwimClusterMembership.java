package com.msp.cloud.swim;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * SWIM-style cluster membership state machine with incarnation numbers,
 * ALIVE / SUSPECT / DEAD transitions, suspicion timeout, and gossip diff merge (Pure Java 21).
 */
public final class SwimClusterMembership {

    public enum MemberState {
        ALIVE, SUSPECT, DEAD
    }

    public record MemberView(String nodeId, String address, MemberState state,
                             long incarnation, Instant updatedAt) {
        public MemberView {
            Objects.requireNonNull(nodeId, "nodeId");
            Objects.requireNonNull(address, "address");
            Objects.requireNonNull(state, "state");
            Objects.requireNonNull(updatedAt, "updatedAt");
        }
    }

    private final String localNodeId;
    private final Duration suspicionTimeout;
    private final Clock clock;
    private final Map<String, MemberView> members = new LinkedHashMap<>();

    public SwimClusterMembership(String localNodeId, String localAddress, Duration suspicionTimeout, Clock clock) {
        this.localNodeId = Objects.requireNonNull(localNodeId, "localNodeId");
        this.suspicionTimeout = Objects.requireNonNull(suspicionTimeout, "suspicionTimeout");
        this.clock = Objects.requireNonNull(clock, "clock");
        members.put(localNodeId, new MemberView(localNodeId, Objects.requireNonNull(localAddress, "localAddress"),
                MemberState.ALIVE, 1L, clock.instant()));
    }

    public synchronized void join(String nodeId, String address) {
        Instant now = clock.instant();
        MemberView existing = members.get(nodeId);
        long inc = existing == null ? 1L : existing.incarnation() + 1L;
        members.put(nodeId, new MemberView(nodeId, address, MemberState.ALIVE, inc, now));
    }

    public synchronized MemberView markSuspect(String nodeId) {
        MemberView current = requireMember(nodeId);
        if (current.state() == MemberState.DEAD) {
            return current;
        }
        if (nodeId.equals(localNodeId)) {
            // Self-refutation: bump incarnation and stay ALIVE
            MemberView refuted = new MemberView(localNodeId, current.address(),
                    MemberState.ALIVE, current.incarnation() + 1L, clock.instant());
            members.put(localNodeId, refuted);
            return refuted;
        }
        MemberView suspect = new MemberView(current.nodeId(), current.address(),
                MemberState.SUSPECT, current.incarnation(), clock.instant());
        members.put(nodeId, suspect);
        return suspect;
    }

    public synchronized MemberView confirmDead(String nodeId) {
        MemberView current = requireMember(nodeId);
        MemberView dead = new MemberView(current.nodeId(), current.address(),
                MemberState.DEAD, current.incarnation(), clock.instant());
        members.put(nodeId, dead);
        return dead;
    }

    public synchronized List<MemberView> expireSuspects() {
        Instant now = clock.instant();
        List<MemberView> newlyDead = new ArrayList<>();
        for (Map.Entry<String, MemberView> e : members.entrySet()) {
            MemberView mv = e.getValue();
            if (mv.state() == MemberState.SUSPECT && !mv.updatedAt().plus(suspicionTimeout).isAfter(now)) {
                MemberView dead = new MemberView(mv.nodeId(), mv.address(), MemberState.DEAD, mv.incarnation(), now);
                e.setValue(dead);
                newlyDead.add(dead);
            }
        }
        return Collections.unmodifiableList(newlyDead);
    }

    /**
     * Merges gossip updates using SWIM precedence: higher incarnation wins;
     * for equal incarnation, DEAD > SUSPECT > ALIVE. Self-suspicion triggers incarnation refutation.
     */
    public synchronized int mergeGossip(List<MemberView> remoteUpdates) {
        Objects.requireNonNull(remoteUpdates, "remoteUpdates");
        int changed = 0;
        Instant now = clock.instant();
        for (MemberView incoming : remoteUpdates) {
            MemberView current = members.get(incoming.nodeId());
            if (incoming.nodeId().equals(localNodeId)) {
                if (incoming.state() != MemberState.ALIVE && incoming.incarnation() >= current.incarnation()) {
                    members.put(localNodeId, new MemberView(localNodeId, current.address(),
                            MemberState.ALIVE, incoming.incarnation() + 1L, now));
                    changed++;
                }
                continue;
            }
            if (current == null || overrides(incoming, current)) {
                members.put(incoming.nodeId(), new MemberView(
                        incoming.nodeId(), incoming.address(), incoming.state(), incoming.incarnation(), now));
                changed++;
            }
        }
        return changed;
    }

    public synchronized List<MemberView> snapshot() {
        return List.copyOf(members.values());
    }

    public synchronized List<MemberView> aliveMembers() {
        return members.values().stream().filter(m -> m.state() == MemberState.ALIVE).toList();
    }

    public synchronized MemberView member(String nodeId) {
        return members.get(nodeId);
    }

    private MemberView requireMember(String nodeId) {
        MemberView mv = members.get(nodeId);
        if (mv == null) {
            throw new IllegalArgumentException("Unknown member: " + nodeId);
        }
        return mv;
    }

    private static boolean overrides(MemberView incoming, MemberView current) {
        if (incoming.incarnation() != current.incarnation()) {
            return incoming.incarnation() > current.incarnation();
        }
        return precedence(incoming.state()) > precedence(current.state());
    }

    private static int precedence(MemberState state) {
        return switch (state) {
            case ALIVE -> 1;
            case SUSPECT -> 2;
            case DEAD -> 3;
        };
    }
}
