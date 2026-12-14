package com.msp.conc.cbregistry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Thread-safe named Circuit Breaker Registry managing independent {@code CLOSED / OPEN / HALF_OPEN}
 * breakers per downstream service name.
 */
public final class CircuitBreakerRegistry {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    public record Config(int failureThreshold, int halfOpenSuccessThreshold, Duration openWaitDuration) {
        public Config {
            if (failureThreshold <= 0 || halfOpenSuccessThreshold <= 0) {
                throw new IllegalArgumentException("Thresholds must be positive");
            }
            Objects.requireNonNull(openWaitDuration, "openWaitDuration");
        }
    }

    public static final class CircuitOpenException extends RuntimeException {
        public CircuitOpenException(String name) {
            super("Circuit breaker is OPEN: " + name);
        }
    }

    public static final class Breaker {
        private final String name;
        private final Config config;
        private final Clock clock;
        private State state = State.CLOSED;
        private int consecutiveFailures;
        private int halfOpenSuccesses;
        private Instant openedAt;

        Breaker(String name, Config config, Clock clock) {
            this.name = name;
            this.config = config;
            this.clock = clock;
        }

        public synchronized State state() {
            if (state == State.OPEN && openedAt != null
                    && !Instant.now(clock).isBefore(openedAt.plus(config.openWaitDuration()))) {
                state = State.HALF_OPEN;
                halfOpenSuccesses = 0;
            }
            return state;
        }

        public <T> T execute(Supplier<T> action) {
            Objects.requireNonNull(action, "action");
            if (state() == State.OPEN) {
                throw new CircuitOpenException(name);
            }
            try {
                T result = action.get();
                recordSuccess();
                return result;
            } catch (RuntimeException e) {
                recordFailure();
                throw e;
            }
        }

        public synchronized void recordSuccess() {
            State current = state();
            if (current == State.HALF_OPEN) {
                halfOpenSuccesses++;
                if (halfOpenSuccesses >= config.halfOpenSuccessThreshold()) {
                    state = State.CLOSED;
                    consecutiveFailures = 0;
                    openedAt = null;
                }
            } else {
                consecutiveFailures = 0;
            }
        }

        public synchronized void recordFailure() {
            State current = state();
            if (current == State.HALF_OPEN) {
                state = State.OPEN;
                openedAt = Instant.now(clock);
                halfOpenSuccesses = 0;
                return;
            }
            consecutiveFailures++;
            if (consecutiveFailures >= config.failureThreshold()) {
                state = State.OPEN;
                openedAt = Instant.now(clock);
            }
        }

        public synchronized void reset() {
            state = State.CLOSED;
            consecutiveFailures = 0;
            halfOpenSuccesses = 0;
            openedAt = null;
        }
    }

    private final Config defaultConfig;
    private final Clock clock;
    private final Map<String, Breaker> breakers = new ConcurrentHashMap<>();

    public CircuitBreakerRegistry(Config defaultConfig, Clock clock) {
        this.defaultConfig = Objects.requireNonNull(defaultConfig, "defaultConfig");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Breaker getOrCreate(String name) {
        return getOrCreate(name, defaultConfig);
    }

    public Breaker getOrCreate(String name, Config config) {
        Objects.requireNonNull(name, "name");
        return breakers.computeIfAbsent(name, n -> new Breaker(n, config, clock));
    }

    public Map<String, State> snapshotStates() {
        Map<String, State> snap = new java.util.LinkedHashMap<>();
        breakers.forEach((k, v) -> snap.put(k, v.state()));
        return snap;
    }
}
