package com.msp.conc.cbslow;

import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Slow-call latency threshold ratio Circuit Breaker with injectable nano-clock (Pure Java 21).
 */
public final class SlowCallCircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    public static final class SlowCircuitOpenException extends RuntimeException {
        public SlowCircuitOpenException(String msg) { super(msg); }
    }

    private final int windowSize;
    private final int minimumCalls;
    private final Duration slowCallThreshold;
    private final double slowCallRateThreshold;
    private final Duration openWaitDuration;
    private final LongSupplier nanoClock;

    private final boolean[] slowRing;
    private int idx = 0;
    private int count = 0;
    private int slowCount = 0;
    private State state = State.CLOSED;
    private long openedAtNanos = 0L;

    public SlowCallCircuitBreaker(int windowSize, int minimumCalls, Duration slowCallThreshold,
                                  double slowCallRateThreshold, Duration openWaitDuration, LongSupplier nanoClock) {
        if (windowSize < 1 || minimumCalls < 1 || minimumCalls > windowSize) {
            throw new IllegalArgumentException("Invalid windowSize/minimumCalls");
        }
        if (slowCallRateThreshold <= 0.0 || slowCallRateThreshold > 1.0) {
            throw new IllegalArgumentException("slowCallRateThreshold must be in (0, 1]");
        }
        this.windowSize = windowSize;
        this.minimumCalls = minimumCalls;
        this.slowCallThreshold = Objects.requireNonNull(slowCallThreshold, "slowCallThreshold");
        this.slowCallRateThreshold = slowCallRateThreshold;
        this.openWaitDuration = Objects.requireNonNull(openWaitDuration, "openWaitDuration");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.slowRing = new boolean[windowSize];
    }

    public synchronized State state() {
        checkHalfOpen();
        return state;
    }

    public synchronized double slowCallRate() {
        return count == 0 ? 0.0 : (double) slowCount / count;
    }

    public <T> T execute(Supplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        synchronized (this) {
            checkHalfOpen();
            if (state == State.OPEN) {
                throw new SlowCircuitOpenException("Slow-call circuit breaker is OPEN");
            }
        }
        long start = nanoClock.getAsLong();
        try {
            return supplier.get();
        } finally {
            long elapsed = Math.max(0L, nanoClock.getAsLong() - start);
            recordDuration(Duration.ofNanos(elapsed));
        }
    }

    public synchronized void recordDuration(Duration duration) {
        boolean isSlow = duration.compareTo(slowCallThreshold) >= 0;
        if (state == State.HALF_OPEN) {
            if (isSlow) {
                tripOpen();
            } else {
                resetClosed();
            }
            return;
        }
        if (count < windowSize) {
            count++;
        } else if (slowRing[idx]) {
            slowCount--;
        }
        slowRing[idx] = isSlow;
        if (isSlow) slowCount++;
        idx = (idx + 1) % windowSize;

        if (count >= minimumCalls && ((double) slowCount / count) >= slowCallRateThreshold) {
            tripOpen();
        }
    }

    private void tripOpen() {
        state = State.OPEN;
        openedAtNanos = nanoClock.getAsLong();
    }

    private void resetClosed() {
        state = State.CLOSED;
        idx = 0;
        count = 0;
        slowCount = 0;
    }

    private void checkHalfOpen() {
        if (state == State.OPEN && (nanoClock.getAsLong() - openedAtNanos) >= openWaitDuration.toNanos()) {
            state = State.HALF_OPEN;
        }
    }
}
