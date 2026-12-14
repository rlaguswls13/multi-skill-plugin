package com.msp.conc.cbcount;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Count-based sliding ring-buffer Circuit Breaker (CLOSED / OPEN / HALF_OPEN) (Pure Java 21).
 */
public final class CountWindowCircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    public static final class CircuitOpenException extends RuntimeException {
        public CircuitOpenException(String msg) { super(msg); }
    }

    private final int windowSize;
    private final int minimumCalls;
    private final double failureRateThreshold;
    private final Duration openWaitDuration;
    private final int halfOpenPermits;
    private final Clock clock;

    private final boolean[] ring;
    private int ringIndex = 0;
    private int recordedCount = 0;
    private int failureCount = 0;

    private State state = State.CLOSED;
    private Instant openedAt = Instant.EPOCH;
    private int halfOpenSuccesses = 0;

    public CountWindowCircuitBreaker(int windowSize, int minimumCalls, double failureRateThreshold,
                                     Duration openWaitDuration, int halfOpenPermits, Clock clock) {
        if (windowSize < 1) throw new IllegalArgumentException("windowSize must be >= 1");
        if (minimumCalls < 1 || minimumCalls > windowSize) throw new IllegalArgumentException("invalid minimumCalls");
        if (failureRateThreshold <= 0.0 || failureRateThreshold > 1.0) throw new IllegalArgumentException("threshold must be (0,1]");
        if (halfOpenPermits < 1) throw new IllegalArgumentException("halfOpenPermits must be >= 1");
        this.windowSize = windowSize;
        this.minimumCalls = minimumCalls;
        this.failureRateThreshold = failureRateThreshold;
        this.openWaitDuration = Objects.requireNonNull(openWaitDuration, "openWaitDuration");
        this.halfOpenPermits = halfOpenPermits;
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ring = new boolean[windowSize];
    }

    public synchronized State state() {
        checkOpenExpiry();
        return state;
    }

    public <T> T execute(Supplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        beforeCall();
        try {
            T result = supplier.get();
            recordSuccess();
            return result;
        } catch (RuntimeException ex) {
            recordFailure();
            throw ex;
        }
    }

    private synchronized void beforeCall() {
        checkOpenExpiry();
        if (state == State.OPEN) {
            throw new CircuitOpenException("Circuit breaker is OPEN");
        }
    }

    public synchronized void recordSuccess() {
        if (state == State.HALF_OPEN) {
            halfOpenSuccesses++;
            if (halfOpenSuccesses >= halfOpenPermits) {
                resetToClosed();
            }
            return;
        }
        recordOutcome(false);
    }

    public synchronized void recordFailure() {
        if (state == State.HALF_OPEN) {
            tripOpen();
            return;
        }
        recordOutcome(true);
        if (recordedCount >= minimumCalls && ((double) failureCount / recordedCount) >= failureRateThreshold) {
            tripOpen();
        }
    }

    public synchronized double failureRate() {
        return recordedCount == 0 ? 0.0 : (double) failureCount / recordedCount;
    }

    private void recordOutcome(boolean failed) {
        if (recordedCount < windowSize) {
            recordedCount++;
        } else if (ring[ringIndex]) {
            failureCount--;
        }
        ring[ringIndex] = failed;
        if (failed) failureCount++;
        ringIndex = (ringIndex + 1) % windowSize;
    }

    private void tripOpen() {
        state = State.OPEN;
        openedAt = clock.instant();
        halfOpenSuccesses = 0;
    }

    private void resetToClosed() {
        state = State.CLOSED;
        ringIndex = 0;
        recordedCount = 0;
        failureCount = 0;
        halfOpenSuccesses = 0;
    }

    private void checkOpenExpiry() {
        if (state == State.OPEN && !openedAt.plus(openWaitDuration).isAfter(clock.instant())) {
            state = State.HALF_OPEN;
            halfOpenSuccesses = 0;
        }
    }
}
