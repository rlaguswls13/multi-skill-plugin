package com.msp.conc.gradient2;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/**
 * Thread-safe Netflix Gradient2 adaptive concurrency limiter.
 *
 * <p>Compares a fast-moving short-window EWMA RTT against a slow-moving long-window EWMA RTT:
 * {@code gradient = max(0.5, min(1.0, rttTolerance * longRtt / shortRtt))}.
 * When {@code gradient == 1.0} (no queueing detected), the concurrency limit grows smoothly by
 * adding {@code queueSize} headroom; when {@code gradient < 1.0} (queueing/congestion detected),
 * the concurrency limit contracts smoothly toward {@code estimatedLimit * gradient}.
 */
public final class Gradient2ConcurrencyLimiter {

    private final Gradient2Config config;
    private final LongSupplier nanoClock;

    private double estimatedLimit;
    private int currentLimit;
    private int inFlight;
    private double shortRttNanos;
    private double longRttNanos;
    private double lastGradient = 1.0;
    private boolean initialized;
    private long totalAcquired;
    private long totalRejected;
    private long totalDropped;

    public Gradient2ConcurrencyLimiter(Gradient2Config config) {
        this(config, System::nanoTime);
    }

    public Gradient2ConcurrencyLimiter(Gradient2Config config, LongSupplier nanoClock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        this.estimatedLimit = config.initialLimit();
        this.currentLimit = config.initialLimit();
    }

    /**
     * Attempts to acquire an execution permit without blocking.
     */
    public synchronized Optional<Permit> tryAcquire() {
        if (inFlight >= currentLimit) {
            totalRejected++;
            return Optional.empty();
        }
        inFlight++;
        totalAcquired++;
        long startNanos = nanoClock.getAsLong();
        return Optional.of(new Permit(startNanos));
    }

    /**
     * Records a raw RTT sample directly and updates the adaptive limit.
     *
     * @param rttNanos observed round-trip time in nanoseconds (must be &gt;= 0)
     * @return updated integer concurrency limit
     */
    public synchronized int recordSample(long rttNanos) {
        if (rttNanos < 0L) {
            throw new IllegalArgumentException("rttNanos must be >= 0, got: " + rttNanos);
        }
        applyRttSample(rttNanos);
        return currentLimit;
    }

    public synchronized int currentLimit() {
        return currentLimit;
    }

    public synchronized double estimatedLimit() {
        return estimatedLimit;
    }

    public synchronized int inFlight() {
        return inFlight;
    }

    public synchronized double lastGradient() {
        return lastGradient;
    }

    public Gradient2Config config() {
        return config;
    }

    public synchronized Gradient2Snapshot snapshot() {
        return new Gradient2Snapshot(
                currentLimit,
                estimatedLimit,
                inFlight,
                shortRttNanos,
                longRttNanos,
                lastGradient,
                totalAcquired,
                totalRejected,
                totalDropped
        );
    }

    private synchronized void completeSuccess(long startNanos) {
        inFlight = Math.max(0, inFlight - 1);
        long rttNanos = Math.max(0L, nanoClock.getAsLong() - startNanos);
        applyRttSample(rttNanos);
    }

    private synchronized void completeDrop() {
        inFlight = Math.max(0, inFlight - 1);
        totalDropped++;
        lastGradient = 0.5;
        double target = estimatedLimit * 0.5;
        updateLimit(target);
    }

    private synchronized void completeIgnore() {
        inFlight = Math.max(0, inFlight - 1);
    }

    private void applyRttSample(long rttNanos) {
        double sample = Math.max(1.0, (double) rttNanos);
        if (!initialized) {
            shortRttNanos = sample;
            longRttNanos = sample;
            initialized = true;
            lastGradient = 1.0;
            updateLimit(estimatedLimit + config.queueSize());
            return;
        }

        shortRttNanos = config.shortAlpha() * sample + (1.0 - config.shortAlpha()) * shortRttNanos;
        longRttNanos = config.longAlpha() * sample + (1.0 - config.longAlpha()) * longRttNanos;

        double rawRatio = (config.rttTolerance() * longRttNanos) / shortRttNanos;
        double gradient = Math.max(0.5, Math.min(1.0, rawRatio));
        lastGradient = gradient;

        double targetLimit = (gradient >= 1.0)
                ? (estimatedLimit + config.queueSize())
                : (estimatedLimit * gradient);

        updateLimit(targetLimit);
    }

    private void updateLimit(double targetLimit) {
        double smoothed = estimatedLimit * (1.0 - config.smoothing()) + targetLimit * config.smoothing();
        estimatedLimit = Math.max(config.minLimit(), Math.min(config.maxLimit(), smoothed));
        currentLimit = (int) Math.max(config.minLimit(), Math.min(config.maxLimit(), Math.round(estimatedLimit)));
    }

    /**
     * Execution permit issued by {@link #tryAcquire()}.
     * All completion methods are idempotent; {@link #close()} defaults to {@link #onSuccess()}.
     */
    public final class Permit implements AutoCloseable {
        private final long startNanos;
        private final AtomicBoolean released = new AtomicBoolean(false);

        private Permit(long startNanos) {
            this.startNanos = startNanos;
        }

        public void onSuccess() {
            if (released.compareAndSet(false, true)) {
                completeSuccess(startNanos);
            }
        }

        public void onDrop() {
            if (released.compareAndSet(false, true)) {
                completeDrop();
            }
        }

        public void onIgnore() {
            if (released.compareAndSet(false, true)) {
                completeIgnore();
            }
        }

        public boolean isReleased() {
            return released.get();
        }

        @Override
        public void close() {
            onSuccess();
        }
    }
}
