package com.msp.conc.disruptorv2;

import java.util.concurrent.locks.LockSupport;

/**
 * Wait strategy used by producers and consumer barriers when spinning for ring buffer capacity or publication.
 */
public enum WaitStrategy {
    /** Lowest latency busy spin using {@link Thread#onSpinWait()}. */
    BUSY_SPIN {
        @Override
        public void pause() {
            Thread.onSpinWait();
        }
    },
    /** Balanced latency and CPU sharing using {@link Thread#yield()}. */
    YIELDING {
        @Override
        public void pause() {
            Thread.yield();
        }
    },
    /** Low CPU usage parking for 1 microsecond. */
    PARK_NANOS {
        @Override
        public void pause() {
            LockSupport.parkNanos(1_000L);
        }
    };

    public abstract void pause();
}
