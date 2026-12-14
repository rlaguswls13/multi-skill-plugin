package com.msp.obs.flapdamp;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Detects and suppresses flapping alerts when state transitions exceed a threshold within a
 * sliding time window, holding suppression until a cooldown elapses without transitions.
 */
public final class AlertFlapDampener {

    private final int maxTransitionsInWindow;
    private final Duration window;
    private final Duration cooldown;
    private final Deque<Instant> transitionTimes = new ArrayDeque<>();
    private Boolean lastState;
    private Instant suppressedUntil;

    public AlertFlapDampener(int maxTransitionsInWindow, Duration window, Duration cooldown) {
        if (maxTransitionsInWindow <= 0) throw new IllegalArgumentException("maxTransitionsInWindow must be positive");
        this.maxTransitionsInWindow = maxTransitionsInWindow;
        this.window = Objects.requireNonNull(window, "window");
        this.cooldown = Objects.requireNonNull(cooldown, "cooldown");
    }

    public synchronized boolean shouldSuppress(boolean firing, Instant now) {
        Objects.requireNonNull(now, "now");
        evictOld(now);
        if (lastState != null && lastState != firing) {
            transitionTimes.addLast(now);
            if (transitionTimes.size() >= maxTransitionsInWindow) {
                suppressedUntil = now.plus(cooldown);
            }
        }
        lastState = firing;
        return suppressedUntil != null && now.isBefore(suppressedUntil);
    }

    public synchronized boolean isFlapping(Instant now) {
        return suppressedUntil != null && now.isBefore(suppressedUntil);
    }

    private void evictOld(Instant now) {
        Instant cutoff = now.minus(window);
        while (!transitionTimes.isEmpty() && transitionTimes.peekFirst().isBefore(cutoff)) {
            transitionTimes.removeFirst();
        }
    }
}
