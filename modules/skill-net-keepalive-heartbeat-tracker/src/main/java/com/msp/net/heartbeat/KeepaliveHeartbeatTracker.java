package com.msp.net.heartbeat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java peer keepalive heartbeat tracker.
 * Evaluates peer liveness (ALIVE, SUSPECT, DEAD) based on configurable heartbeat interval and miss thresholds.
 */
public final class KeepaliveHeartbeatTracker {

    public enum PeerStatus { ALIVE, SUSPECT, DEAD }

    public record PeerState(String peerId, Instant lastHeartbeat, PeerStatus status, long missedIntervals) {}

    private final Clock clock;
    private final Duration heartbeatInterval;
    private final int suspectAfterMisses;
    private final int deadAfterMisses;
    private final Map<String, Instant> lastSeen = new LinkedHashMap<>();

    public KeepaliveHeartbeatTracker(Clock clock, Duration heartbeatInterval, int suspectAfterMisses, int deadAfterMisses) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.heartbeatInterval = Objects.requireNonNull(heartbeatInterval, "heartbeatInterval");
        if (heartbeatInterval.isZero() || heartbeatInterval.isNegative()) {
            throw new IllegalArgumentException("heartbeatInterval must be positive");
        }
        if (suspectAfterMisses <= 0 || deadAfterMisses <= suspectAfterMisses) {
            throw new IllegalArgumentException("Require 0 < suspectAfterMisses < deadAfterMisses");
        }
        this.suspectAfterMisses = suspectAfterMisses;
        this.deadAfterMisses = deadAfterMisses;
    }

    public synchronized void recordHeartbeat(String peerId) {
        if (peerId == null || peerId.isBlank()) throw new IllegalArgumentException("peerId blank");
        lastSeen.put(peerId, clock.instant());
    }

    public synchronized void removePeer(String peerId) {
        lastSeen.remove(peerId);
    }

    public synchronized PeerState inspect(String peerId) {
        Instant seen = lastSeen.get(peerId);
        if (seen == null) {
            throw new IllegalArgumentException("Unknown peer: " + peerId);
        }
        return evaluate(peerId, seen, clock.instant());
    }

    public synchronized List<PeerState> inspectAll() {
        Instant now = clock.instant();
        return lastSeen.entrySet().stream()
                .map(e -> evaluate(e.getKey(), e.getValue(), now))
                .toList();
    }

    public synchronized List<String> deadPeers() {
        return inspectAll().stream()
                .filter(p -> p.status() == PeerStatus.DEAD)
                .map(PeerState::peerId)
                .toList();
    }

    private PeerState evaluate(String peerId, Instant seen, Instant now) {
        long elapsedMs = Math.max(0L, Duration.between(seen, now).toMillis());
        long intervalMs = Math.max(1L, heartbeatInterval.toMillis());
        long misses = elapsedMs / intervalMs;
        PeerStatus status;
        if (misses >= deadAfterMisses) {
            status = PeerStatus.DEAD;
        } else if (misses >= suspectAfterMisses) {
            status = PeerStatus.SUSPECT;
        } else {
            status = PeerStatus.ALIVE;
        }
        return new PeerState(peerId, seen, status, misses);
    }
}
