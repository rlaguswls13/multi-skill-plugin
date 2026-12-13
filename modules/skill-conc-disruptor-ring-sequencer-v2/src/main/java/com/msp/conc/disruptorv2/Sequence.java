package com.msp.conc.disruptorv2;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Monotonic sequence cursor used to track producer and consumer progress in {@link MultiProducerRingSequencer}.
 */
public final class Sequence {

    public static final long INITIAL_VALUE = -1L;

    private final AtomicLong value;

    public Sequence() {
        this(INITIAL_VALUE);
    }

    public Sequence(long initialValue) {
        this.value = new AtomicLong(initialValue);
    }

    public long get() {
        return value.get();
    }

    public long getAcquire() {
        return value.getAcquire();
    }

    public void set(long newValue) {
        value.set(newValue);
    }

    public void setRelease(long newValue) {
        value.setRelease(newValue);
    }

    public boolean compareAndSet(long expected, long update) {
        return value.compareAndSet(expected, update);
    }

    public long incrementAndGet() {
        return value.incrementAndGet();
    }

    @Override
    public String toString() {
        return Long.toString(value.get());
    }
}
