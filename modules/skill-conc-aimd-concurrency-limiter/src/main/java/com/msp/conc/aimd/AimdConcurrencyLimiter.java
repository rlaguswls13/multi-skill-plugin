package com.msp.conc.aimd;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/**
 * Thread-safe TCP AIMD (Additive Increase / Multiplicative Decrease) adaptive concurrency limiter.
 *
 * <p>Healthy completions with RTT &lt;= {@code rttThreshold} increase the concurrency limit additively
 * up to {@code maxLimit}. Drops/timeouts or completions whose RTT exceeds {@code rttThreshold}
 * reduce the concurrency limit multiplicatively down to {@code minLimit}.
 */
public final class AimdConcurrencyLimiter {

    private final AimdConfig config;
    private final LongSupplier nanoClock;

    private int currentLimit;
    private int inFlight;
    private long totalAcquired;
    private long totalRejected;
    private long totalDropped;

    public AimdConcurrencyLimiter(AimdConfig config) {
        this(config, System::nanoTime);
    }

    public AimdConcurrencyLimiter(AimdConfig config, LongSupplier nanoClock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        this.currentLimit = config.initialLimit();
    }

    /**
     * Attempts to acquire an execution permit without blocking.
     *
     * @return {@link Optional} containing an {@link AutoCloseable} {@link Permit} if concurrency
     *         is below the current limit, or {@link Optional#empty()} when saturated.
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

    public synchronized int currentLimit() {
        return currentLimit;
    }

    public synchronized int inFlight() {
        return inFlight;
    }

    public AimdConfig config() {
        return config;
    }

    public synchronized AimdSnapshot snapshot() {
        return new AimdSnapshot(currentLimit, inFlight, totalAcquired, totalRejected, totalDropped);
    }

    private synchronized void completeSuccess(long startNanos) {
        inFlight = Math.max(0, inFlight - 1);
        long rttNanos = Math.max(0L, nanoClock.getAsLong() - startNanos);
        if (rttNanos > config.rttThresholdNanos()) {
            decreaseLimit();
        } else {
            increaseLimit();
        }
    }

    private synchronized void completeDrop() {
        inFlight = Math.max(0, inFlight - 1);
        totalDropped++;
        decreaseLimit();
    }

    private synchronized void completeIgnore() {
        inFlight = Math.max(0, inFlight - 1);
    }

    private void increaseLimit() {
        long next = (long) currentLimit + config.additiveIncrement();
        currentLimit = (int) Math.min(config.maxLimit(), next);
    }

    private void decreaseLimit() {
        int decreased = (int) Math.floor(currentLimit * config.backoffRatio());
        if (decreased >= currentLimit && currentLimit > config.minLimit()) {
            decreased = currentLimit - 1;
        }
        currentLimit = Math.max(config.minLimit(), decreased);
    }

    /**
     * Execution permit issued by {@link #tryAcquire()}.
     *
     * <p>Call {@link #onSuccess()}, {@link #onDrop()}, or {@link #onIgnore()} explicitly, or use
     * try-with-resources where {@link #close()} defaults to {@link #onSuccess()} if not yet released.
     * All completion methods are idempotent.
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
