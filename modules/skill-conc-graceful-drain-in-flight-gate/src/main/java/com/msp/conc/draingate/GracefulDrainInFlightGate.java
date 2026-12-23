package com.msp.conc.draingate;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Coordinates graceful service shutdown by atomically rejecting new incoming work
 * once draining starts and waiting until all active in-flight permits are released.
 */
public final class GracefulDrainInFlightGate {

    public final class Permit implements AutoCloseable {
        private boolean released;

        @Override
        public void close() {
            lock.lock();
            try {
                if (!released) {
                    released = true;
                    inFlight--;
                    if (draining && inFlight == 0) {
                        drained.signalAll();
                    }
                }
            } finally {
                lock.unlock();
            }
        }
    }

    private final ReentrantLock lock = new ReentrantLock();
    private final Condition drained = lock.newCondition();
    private boolean draining = false;
    private int inFlight = 0;

    public Optional<Permit> tryEnter() {
        lock.lock();
        try {
            if (draining) {
                return Optional.empty();
            }
            inFlight++;
            return Optional.of(new Permit());
        } finally {
            lock.unlock();
        }
    }

    public boolean beginDrainAndAwait(Duration timeout) throws InterruptedException {
        long nanos = timeout.toNanos();
        lock.lock();
        try {
            draining = true;
            while (inFlight > 0) {
                if (nanos <= 0L) {
                    return false;
                }
                nanos = drained.awaitNanos(nanos);
            }
            return true;
        } finally {
            lock.unlock();
        }
    }

    public int inFlightCount() {
        lock.lock();
        try {
            return inFlight;
        } finally {
            lock.unlock();
        }
    }

    public boolean isDraining() {
        lock.lock();
        try {
            return draining;
        } finally {
            lock.unlock();
        }
    }
}
