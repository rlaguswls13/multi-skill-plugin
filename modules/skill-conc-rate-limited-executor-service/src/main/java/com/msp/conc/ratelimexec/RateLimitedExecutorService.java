package com.msp.conc.ratelimexec;

import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * TPS-limited task execution decorator with injectable nano-clock token bucket pacing.
 */
public final class RateLimitedExecutorService implements AutoCloseable {

    private final ExecutorService delegate;
    private final double permitsPerSecond;
    private final double maxBurst;
    private final LongSupplier nanoClock;
    private final Object lock = new Object();

    private double availablePermits;
    private long lastRefillNanos;
    private final AtomicLong acceptedCount = new AtomicLong(0);
    private final AtomicLong rejectedCount = new AtomicLong(0);

    public RateLimitedExecutorService(ExecutorService delegate, double permitsPerSecond, double maxBurst, LongSupplier nanoClock) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        if (permitsPerSecond <= 0 || maxBurst <= 0) {
            throw new IllegalArgumentException("permitsPerSecond and maxBurst must be > 0");
        }
        this.permitsPerSecond = permitsPerSecond;
        this.maxBurst = maxBurst;
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        this.availablePermits = maxBurst;
        this.lastRefillNanos = nanoClock.getAsLong();
    }

    public <T> CompletableFuture<T> trySubmit(Callable<T> task) {
        Objects.requireNonNull(task, "task must not be null");
        if (!tryAcquirePermit()) {
            rejectedCount.incrementAndGet();
            return CompletableFuture.failedFuture(new IllegalStateException("Rate limit exceeded"));
        }
        acceptedCount.incrementAndGet();
        CompletableFuture<T> future = new CompletableFuture<>();
        delegate.execute(() -> {
            try {
                future.complete(task.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future;
    }

    private boolean tryAcquirePermit() {
        synchronized (lock) {
            long now = nanoClock.getAsLong();
            long elapsed = Math.max(0L, now - lastRefillNanos);
            if (elapsed > 0) {
                double added = (elapsed / 1_000_000_000.0) * permitsPerSecond;
                availablePermits = Math.min(maxBurst, availablePermits + added);
                lastRefillNanos = now;
            }
            if (availablePermits >= 1.0) {
                availablePermits -= 1.0;
                return true;
            }
            return false;
        }
    }

    public long acceptedCount() {
        return acceptedCount.get();
    }

    public long rejectedCount() {
        return rejectedCount.get();
    }

    @Override
    public void close() {
        delegate.shutdown();
    }
}
