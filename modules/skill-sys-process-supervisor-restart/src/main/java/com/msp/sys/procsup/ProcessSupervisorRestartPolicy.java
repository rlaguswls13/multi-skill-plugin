package com.msp.sys.procsup;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Pure Java Erlang/systemd-style process supervisor restart policy.
 * Tracks crash timestamps in a sliding window, applies exponential backoff on restart,
 * and transitions to {@code GIVE_UP} if crash intensity exceeds {@code maxRestarts} within {@code window}.
 */
public final class ProcessSupervisorRestartPolicy {

    public enum Action { RESTART, GIVE_UP }

    public record RestartDecision(Action action, Duration backoffDelay, int crashesInWindow) {}

    private final int maxRestarts;
    private final Duration window;
    private final Duration initialBackoff;
    private final Duration maxBackoff;
    private final Clock clock;
    private final Deque<Instant> crashTimestamps = new ArrayDeque<>();

    public ProcessSupervisorRestartPolicy(
            int maxRestarts,
            Duration window,
            Duration initialBackoff,
            Duration maxBackoff,
            Clock clock
    ) {
        if (maxRestarts <= 0) throw new IllegalArgumentException("maxRestarts must be > 0");
        this.maxRestarts = maxRestarts;
        this.window = Objects.requireNonNull(window, "window");
        this.initialBackoff = Objects.requireNonNull(initialBackoff, "initialBackoff");
        this.maxBackoff = Objects.requireNonNull(maxBackoff, "maxBackoff");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized RestartDecision onProcessCrash(int exitCode) {
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        while (!crashTimestamps.isEmpty() && !crashTimestamps.peekFirst().isAfter(cutoff)) {
            crashTimestamps.pollFirst();
        }
        crashTimestamps.addLast(now);
        int count = crashTimestamps.size();
        if (count > maxRestarts) {
            return new RestartDecision(Action.GIVE_UP, Duration.ZERO, count);
        }
        long mult = 1L << Math.min(20, count - 1);
        long backoffMs = Math.min(maxBackoff.toMillis(), initialBackoff.toMillis() * mult);
        return new RestartDecision(Action.RESTART, Duration.ofMillis(backoffMs), count);
    }

    public synchronized void onStableRun() {
        crashTimestamps.clear();
    }
}
