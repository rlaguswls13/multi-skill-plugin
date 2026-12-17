package com.msp.net.connpool;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Pure Java generic bounded connection pool with health-check on borrow,
 * idle TTL eviction, and {@link AutoCloseable} lease handles.
 */
public final class GenericConnectionPool<T> implements AutoCloseable {

    public final class Lease implements AutoCloseable {
        private final T resource;
        private boolean released;

        private Lease(T resource) {
            this.resource = resource;
        }

        public T get() {
            if (released) throw new IllegalStateException("Lease already released");
            return resource;
        }

        public void invalidate() {
            if (!released) {
                released = true;
                releaseInternal(resource, true);
            }
        }

        @Override
        public void close() {
            if (!released) {
                released = true;
                releaseInternal(resource, false);
            }
        }
    }

    private record PooledItem<T>(T resource, Instant returnedAt) {}

    private final int maxTotal;
    private final Duration maxIdle;
    private final Supplier<T> factory;
    private final Predicate<T> validator;
    private final Consumer<T> destroyer;
    private final Clock clock;
    private final Deque<PooledItem<T>> idle = new ArrayDeque<>();
    private int totalCreated;
    private int activeCount;
    private boolean closed;

    public GenericConnectionPool(
            int maxTotal,
            Duration maxIdle,
            Supplier<T> factory,
            Predicate<T> validator,
            Consumer<T> destroyer,
            Clock clock
    ) {
        if (maxTotal <= 0) throw new IllegalArgumentException("maxTotal must be > 0");
        this.maxTotal = maxTotal;
        this.maxIdle = Objects.requireNonNull(maxIdle, "maxIdle");
        this.factory = Objects.requireNonNull(factory, "factory");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.destroyer = Objects.requireNonNull(destroyer, "destroyer");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized Lease borrow() {
        if (closed) throw new IllegalStateException("Pool is closed");
        evictExpiredIdle();
        while (!idle.isEmpty()) {
            PooledItem<T> item = idle.pollFirst();
            if (validator.test(item.resource())) {
                activeCount++;
                return new Lease(item.resource());
            } else {
                destroyer.accept(item.resource());
                totalCreated--;
            }
        }
        if (totalCreated >= maxTotal) {
            throw new IllegalStateException("Connection pool exhausted (maxTotal=" + maxTotal + ")");
        }
        T created = Objects.requireNonNull(factory.get(), "factory returned null");
        totalCreated++;
        activeCount++;
        return new Lease(created);
    }

    public synchronized int evictExpiredIdle() {
        Instant cutoff = clock.instant().minus(maxIdle);
        int evicted = 0;
        var it = idle.iterator();
        while (it.hasNext()) {
            PooledItem<T> item = it.next();
            if (!item.returnedAt().isAfter(cutoff)) {
                it.remove();
                destroyer.accept(item.resource());
                totalCreated--;
                evicted++;
            }
        }
        return evicted;
    }

    public synchronized int activeCount() { return activeCount; }
    public synchronized int idleCount() { return idle.size(); }

    private synchronized void releaseInternal(T resource, boolean broken) {
        activeCount--;
        if (closed || broken || !validator.test(resource)) {
            destroyer.accept(resource);
            totalCreated--;
        } else {
            idle.addFirst(new PooledItem<>(resource, clock.instant()));
        }
    }

    @Override
    public synchronized void close() {
        closed = true;
        while (!idle.isEmpty()) {
            destroyer.accept(idle.pollFirst().resource());
            totalCreated--;
        }
    }
}
