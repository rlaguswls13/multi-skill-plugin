package com.msp.cloud.prestop;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Kubernetes PreStop graceful shutdown coordinator transitioning RUNNING -&gt; DRAINING -&gt; STOPPED while draining in-flight requests (Pure Java 21).
 */
public final class GracefulPreStopCoordinator {

    public enum Phase {
        RUNNING, DRAINING, STOPPED
    }

    public final class InFlightScope implements AutoCloseable {
        private boolean closed = false;
        @Override
        public void close() {
            if (!closed) {
                closed = true;
                decrementInFlight();
            }
        }
    }

    private final AtomicReference<Phase> phase = new AtomicReference<>(Phase.RUNNING);
    private final AtomicInteger inFlight = new AtomicInteger(0);
    private final Object drainLock = new Object();

    public Phase phase() {
        return phase.get();
    }

    public boolean isReady() {
        return phase.get() == Phase.RUNNING;
    }

    public int inFlightCount() {
        return inFlight.get();
    }

    public InFlightScope tryEnterRequest() {
        if (phase.get() != Phase.RUNNING) return null;
        inFlight.incrementAndGet();
        if (phase.get() != Phase.RUNNING) {
            decrementInFlight();
            return null;
        }
        return new InFlightScope();
    }

    /** Begins draining (fails readiness immediately) and waits up to timeoutMillis for in-flight requests to reach 0. */
    public boolean beginPreStopAndDrain(long timeoutMillis) throws InterruptedException {
        phase.compareAndSet(Phase.RUNNING, Phase.DRAINING);
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(0L, timeoutMillis));
        synchronized (drainLock) {
            while (inFlight.get() > 0) {
                long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (remainingMs <= 0) break;
                drainLock.wait(Math.min(remainingMs, 20L));
            }
        }
        boolean drained = inFlight.get() == 0;
        phase.set(Phase.STOPPED);
        return drained;
    }

    private void decrementInFlight() {
        if (inFlight.decrementAndGet() <= 0) {
            synchronized (drainLock) {
                drainLock.notifyAll();
            }
        }
    }
}
