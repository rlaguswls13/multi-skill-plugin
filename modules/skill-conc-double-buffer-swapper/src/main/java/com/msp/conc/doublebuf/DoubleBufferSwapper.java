package com.msp.conc.doublebuf;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Pure Java Double-Buffer Swapper.
 * Readers read lock-free from the active front buffer while a writer prepares the inactive back buffer
 * and atomically flips active index on {@link #swap()}.
 */
public final class DoubleBufferSwapper<T> {

    private final Object[] buffers;
    private final AtomicInteger frontIndex = new AtomicInteger(0);
    private final AtomicLong swapCount = new AtomicLong(0L);

    public DoubleBufferSwapper(T initialFront, T initialBack) {
        Objects.requireNonNull(initialFront, "initialFront");
        Objects.requireNonNull(initialBack, "initialBack");
        this.buffers = new Object[]{initialFront, initialBack};
    }

    @SuppressWarnings("unchecked")
    public T front() {
        return (T) buffers[frontIndex.get()];
    }

    @SuppressWarnings("unchecked")
    public synchronized T back() {
        return (T) buffers[1 - frontIndex.get()];
    }

    public synchronized T writeBackAndSwap(Consumer<T> writer) {
        Objects.requireNonNull(writer, "writer");
        T backBuf = back();
        writer.accept(backBuf);
        return swap();
    }

    public synchronized T swap() {
        int next = 1 - frontIndex.get();
        frontIndex.set(next);
        swapCount.incrementAndGet();
        return front();
    }

    public long swapCount() {
        return swapCount.get();
    }
}
