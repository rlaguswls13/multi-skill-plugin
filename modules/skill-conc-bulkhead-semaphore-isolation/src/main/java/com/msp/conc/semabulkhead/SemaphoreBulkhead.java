package com.msp.conc.semabulkhead;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

/**
 * Semaphore-based bulkhead isolator that caps concurrent calls with optional bounded wait timeout
 * and tracks accepted/rejected call counters.
 */
public final class SemaphoreBulkhead {

    public static final class BulkheadFullException extends RuntimeException {
        public BulkheadFullException(String message) {
            super(message);
        }
    }

    private final int maxConcurrentCalls;
    private final Duration maxWaitDuration;
    private final Semaphore semaphore;
    private final LongAdder acceptedCount = new LongAdder();
    private final LongAdder rejectedCount = new LongAdder();

    public SemaphoreBulkhead(int maxConcurrentCalls, Duration maxWaitDuration) {
        if (maxConcurrentCalls <= 0) throw new IllegalArgumentException("maxConcurrentCalls must be positive");
        Objects.requireNonNull(maxWaitDuration, "maxWaitDuration");
        if (maxWaitDuration.isNegative()) throw new IllegalArgumentException("maxWaitDuration must not be negative");
        this.maxConcurrentCalls = maxConcurrentCalls;
        this.maxWaitDuration = maxWaitDuration;
        this.semaphore = new Semaphore(maxConcurrentCalls, true);
    }

    public <T> T execute(Supplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        boolean acquired;
        try {
            acquired = maxWaitDuration.isZero()
                    ? semaphore.tryAcquire()
                    : semaphore.tryAcquire(maxWaitDuration.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            rejectedCount.increment();
            throw new BulkheadFullException("Interrupted while waiting for bulkhead permit");
        }
        if (!acquired) {
            rejectedCount.increment();
            throw new BulkheadFullException("Bulkhead permits exhausted (max=" + maxConcurrentCalls + ")");
        }
        acceptedCount.increment();
        try {
            return supplier.get();
        } finally {
            semaphore.release();
        }
    }

    public int availablePermits() { return semaphore.availablePermits(); }
    public long acceptedCount() { return acceptedCount.sum(); }
    public long rejectedCount() { return rejectedCount.sum(); }
}
