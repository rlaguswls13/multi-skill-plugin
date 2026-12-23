package com.msp.test.circuitsim;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 deterministic circuit breaker state-transition scenario simulator.
 */
public final class CircuitStateSimulator {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    public record Transition(State from, State to, Instant timestamp, String reason) {
    }

    private final Clock clock;
    private final int failureThreshold;
    private final Duration openDuration;
    private final int halfOpenSuccessesRequired;

    private State state = State.CLOSED;
    private int consecutiveFailures;
    private int halfOpenSuccesses;
    private Instant openedAt;
    private final List<Transition> history = new ArrayList<>();

    public CircuitStateSimulator(Clock clock, int failureThreshold, Duration openDuration, int halfOpenSuccessesRequired) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (failureThreshold <= 0 || halfOpenSuccessesRequired <= 0) {
            throw new IllegalArgumentException("Thresholds must be positive");
        }
        this.failureThreshold = failureThreshold;
        this.openDuration = Objects.requireNonNull(openDuration, "openDuration must not be null");
        this.halfOpenSuccessesRequired = halfOpenSuccessesRequired;
    }

    public boolean allowCall() {
        Instant now = clock.instant();
        if (state == State.OPEN && !now.isBefore(openedAt.plus(openDuration))) {
            transitionTo(State.HALF_OPEN, now, "open_duration_elapsed");
            halfOpenSuccesses = 0;
        }
        return state != State.OPEN;
    }

    public void recordSuccess() {
        Instant now = clock.instant();
        if (state == State.HALF_OPEN) {
            halfOpenSuccesses++;
            if (halfOpenSuccesses >= halfOpenSuccessesRequired) {
                consecutiveFailures = 0;
                transitionTo(State.CLOSED, now, "half_open_recovered");
            }
        } else if (state == State.CLOSED) {
            consecutiveFailures = 0;
        }
    }

    public void recordFailure() {
        Instant now = clock.instant();
        if (state == State.HALF_OPEN) {
            openedAt = now;
            transitionTo(State.OPEN, now, "half_open_probe_failed");
        } else if (state == State.CLOSED) {
            consecutiveFailures++;
            if (consecutiveFailures >= failureThreshold) {
                openedAt = now;
                transitionTo(State.OPEN, now, "failure_threshold_reached");
            }
        }
    }

    public State state() {
        return state;
    }

    public List<Transition> history() {
        return List.copyOf(history);
    }

    private void transitionTo(State next, Instant at, String reason) {
        history.add(new Transition(state, next, at, reason));
        state = next;
    }
}
