package com.msp.conc.wsdeque;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Chase-Lev style bounded circular work-stealing deque (owner LIFO bottom, thieves FIFO top).
 */
public final class WorkStealingDequeLite<T> {

    private final AtomicReferenceArray<T> buffer;
    private final int mask;
    private final AtomicLong top = new AtomicLong(0);
    private final AtomicLong bottom = new AtomicLong(0);

    public WorkStealingDequeLite(int capacityPowerOfTwo) {
        if (capacityPowerOfTwo <= 0 || (capacityPowerOfTwo & (capacityPowerOfTwo - 1)) != 0) {
            throw new IllegalArgumentException("capacity must be a positive power of two");
        }
        this.buffer = new AtomicReferenceArray<>(capacityPowerOfTwo);
        this.mask = capacityPowerOfTwo - 1;
    }

    public boolean pushBottom(T task) {
        Objects.requireNonNull(task, "task must not be null");
        long b = bottom.get();
        long t = top.get();
        if (b - t > mask) {
            return false; // full
        }
        buffer.set((int) (b & mask), task);
        bottom.lazySet(b + 1);
        return true;
    }

    public Optional<T> popBottom() {
        long b = bottom.get() - 1;
        bottom.set(b);
        long t = top.get();
        if (t <= b) {
            T task = buffer.get((int) (b & mask));
            if (t == b) {
                if (!top.compareAndSet(t, t + 1)) {
                    bottom.set(t + 1);
                    return Optional.empty();
                }
                bottom.set(t + 1);
            }
            return Optional.ofNullable(task);
        } else {
            bottom.set(t);
            return Optional.empty();
        }
    }

    public Optional<T> stealTop() {
        long t = top.get();
        long b = bottom.get();
        if (t < b) {
            T task = buffer.get((int) (t & mask));
            if (top.compareAndSet(t, t + 1)) {
                return Optional.ofNullable(task);
            }
        }
        return Optional.empty();
    }

    public int size() {
        return (int) Math.max(0, bottom.get() - top.get());
    }
}
