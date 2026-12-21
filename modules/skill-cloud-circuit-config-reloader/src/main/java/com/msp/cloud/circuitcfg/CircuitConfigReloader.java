package com.msp.cloud.circuitcfg;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Pure Java hot-reloadable Circuit Breaker configuration holder with strict validation,
 * versioned history, listener notification, and one-step rollback.
 */
public final class CircuitConfigReloader {

    public record CircuitConfig(
            long version,
            double failureRateThreshold,
            int minimumCalls,
            Duration openWaitDuration,
            int halfOpenPermits
    ) {
        public CircuitConfig {
            if (failureRateThreshold <= 0.0 || failureRateThreshold > 1.0) {
                throw new IllegalArgumentException("failureRateThreshold must be in (0, 1]");
            }
            if (minimumCalls <= 0) throw new IllegalArgumentException("minimumCalls must be > 0");
            Objects.requireNonNull(openWaitDuration, "openWaitDuration");
            if (openWaitDuration.isNegative() || openWaitDuration.isZero()) {
                throw new IllegalArgumentException("openWaitDuration must be > 0");
            }
            if (halfOpenPermits <= 0) throw new IllegalArgumentException("halfOpenPermits must be > 0");
        }
    }

    private final AtomicReference<CircuitConfig> current;
    private final List<CircuitConfig> history = new ArrayList<>();
    private final List<Consumer<CircuitConfig>> listeners = new CopyOnWriteArrayList<>();

    public CircuitConfigReloader(CircuitConfig initial) {
        Objects.requireNonNull(initial, "initial");
        this.current = new AtomicReference<>(initial);
        this.history.add(initial);
    }

    public CircuitConfig current() {
        return current.get();
    }

    public void addListener(Consumer<CircuitConfig> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public synchronized CircuitConfig reload(
            double failureRateThreshold, int minimumCalls, Duration openWaitDuration, int halfOpenPermits) {
        long nextVer = current.get().version() + 1;
        CircuitConfig next = new CircuitConfig(nextVer, failureRateThreshold, minimumCalls, openWaitDuration, halfOpenPermits);
        current.set(next);
        history.add(next);
        for (Consumer<CircuitConfig> l : listeners) {
            l.accept(next);
        }
        return next;
    }

    public synchronized CircuitConfig rollback() {
        if (history.size() < 2) {
            throw new IllegalStateException("No previous configuration to rollback to");
        }
        history.remove(history.size() - 1);
        CircuitConfig prev = history.get(history.size() - 1);
        current.set(prev);
        for (Consumer<CircuitConfig> l : listeners) {
            l.accept(prev);
        }
        return prev;
    }
}
