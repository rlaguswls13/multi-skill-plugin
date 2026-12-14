package com.msp.sql.leaktracker;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active JDBC connection leases with borrow timestamps, thread names, and stack traces
 * to detect leaked connections exceeding a configured threshold.
 */
public final class ConnectionLeakTracker {

    public record ActiveLease(String connectionId, String threadName, Instant borrowedAt, StackTraceElement[] stackTrace) {}

    public record LeakReport(String connectionId, String threadName, Duration heldDuration, StackTraceElement[] stackTrace) {}

    private final Clock clock;
    private final Duration leakThreshold;
    private final Map<String, ActiveLease> active = new ConcurrentHashMap<>();

    public ConnectionLeakTracker(Clock clock, Duration leakThreshold) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.leakThreshold = Objects.requireNonNull(leakThreshold, "leakThreshold");
        if (leakThreshold.isNegative() || leakThreshold.isZero()) {
            throw new IllegalArgumentException("leakThreshold must be positive");
        }
    }

    public void onBorrow(String connectionId) {
        Objects.requireNonNull(connectionId, "connectionId");
        Thread t = Thread.currentThread();
        active.put(connectionId, new ActiveLease(connectionId, t.getName(), Instant.now(clock), t.getStackTrace()));
    }

    public boolean onReturn(String connectionId) {
        Objects.requireNonNull(connectionId, "connectionId");
        return active.remove(connectionId) != null;
    }

    public int activeCount() {
        return active.size();
    }

    public List<LeakReport> detectLeaks() {
        Instant now = Instant.now(clock);
        List<LeakReport> leaks = new ArrayList<>();
        for (ActiveLease lease : active.values()) {
            Duration held = Duration.between(lease.borrowedAt(), now);
            if (held.compareTo(leakThreshold) >= 0) {
                leaks.add(new LeakReport(lease.connectionId(), lease.threadName(), held, lease.stackTrace()));
            }
        }
        return leaks;
    }
}
