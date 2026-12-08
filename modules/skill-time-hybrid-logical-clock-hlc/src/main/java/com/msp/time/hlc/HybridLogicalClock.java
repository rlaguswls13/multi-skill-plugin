package com.msp.time.hlc;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe Hybrid Logical Clock (Kulkarni et al., 2014) combining physical wall clock
 * time with a 16-bit logical counter to guarantee causal monotonicity and total ordering
 * across distributed nodes.
 */
public final class HybridLogicalClock {

    public static final long DEFAULT_MAX_DRIFT_MS = 60_000L;

    private final String nodeId;
    private final Clock clock;
    private final long maxDriftMs;

    private long lastPhysicalMs;
    private int lastLogical;
    private boolean initialized;

    public HybridLogicalClock(String nodeId) {
        this(nodeId, Clock.systemUTC(), DEFAULT_MAX_DRIFT_MS);
    }

    public HybridLogicalClock(String nodeId, Clock clock, long maxDriftMs) {
        // Validate nodeId format via HlcTimestamp constraint
        new HlcTimestamp(0L, 0, nodeId);
        this.nodeId = nodeId;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (maxDriftMs < 0) {
            throw new IllegalArgumentException("maxDriftMs must not be negative");
        }
        this.maxDriftMs = maxDriftMs;
    }

    public String nodeId() {
        return nodeId;
    }

    public long maxDriftMs() {
        return maxDriftMs;
    }

    /**
     * Generates a strictly monotonic HLC timestamp for a local event.
     */
    public synchronized HlcTimestamp now() {
        long pt = clock.millis();
        if (!initialized) {
            lastPhysicalMs = pt;
            lastLogical = 0;
            initialized = true;
            return new HlcTimestamp(lastPhysicalMs, lastLogical, nodeId);
        }

        if (pt > lastPhysicalMs) {
            lastPhysicalMs = pt;
            lastLogical = 0;
        } else {
            if (lastLogical >= HlcTimestamp.MAX_LOGICAL_COUNTER) {
                throw new IllegalStateException("HLC logical counter overflow at physicalTimeMs=" + lastPhysicalMs);
            }
            lastLogical++;
        }
        return new HlcTimestamp(lastPhysicalMs, lastLogical, nodeId);
    }

    /**
     * Updates the local clock upon receiving a remote event timestamp and returns a new
     * local timestamp causally greater than both the previous local state and {@code remote}.
     *
     * @throws IllegalStateException if remote physical time exceeds {@code maxDriftMs} ahead of local wall clock
     *                               or if the 16-bit logical counter overflows
     */
    public synchronized HlcTimestamp receive(HlcTimestamp remote) {
        Objects.requireNonNull(remote, "remote timestamp must not be null");
        long pt = clock.millis();

        if (remote.physicalTimeMs() - pt > maxDriftMs) {
            throw new IllegalStateException(
                    "Remote HLC timestamp exceeds max clock drift (" + maxDriftMs + "ms): remote="
                            + remote.physicalTimeMs() + ", localPt=" + pt);
        }

        if (!initialized) {
            initialized = true;
            if (pt > remote.physicalTimeMs()) {
                lastPhysicalMs = pt;
                lastLogical = 0;
            } else {
                lastPhysicalMs = remote.physicalTimeMs();
                lastLogical = incrementLogical(remote.logicalCounter());
            }
            return new HlcTimestamp(lastPhysicalMs, lastLogical, nodeId);
        }

        long lPrev = lastPhysicalMs;
        long lRemote = remote.physicalTimeMs();
        long lNew = Math.max(Math.max(lPrev, lRemote), pt);

        if (lNew == lPrev && lNew == lRemote) {
            lastLogical = incrementLogical(Math.max(lastLogical, remote.logicalCounter()));
        } else if (lNew == lPrev) {
            lastLogical = incrementLogical(lastLogical);
        } else if (lNew == lRemote) {
            lastLogical = incrementLogical(remote.logicalCounter());
        } else {
            lastLogical = 0;
        }
        lastPhysicalMs = lNew;
        return new HlcTimestamp(lastPhysicalMs, lastLogical, nodeId);
    }

    public synchronized Optional<HlcTimestamp> current() {
        if (!initialized) {
            return Optional.empty();
        }
        return Optional.of(new HlcTimestamp(lastPhysicalMs, lastLogical, nodeId));
    }

    private int incrementLogical(int value) {
        if (value >= HlcTimestamp.MAX_LOGICAL_COUNTER) {
            throw new IllegalStateException("HLC logical counter overflow");
        }
        return value + 1;
    }
}
