package com.msp.conc.wheeltimer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * O(1) Hashed Timing Wheel for large-scale delayed task scheduling (deterministic tick-driven).
 */
public final class HashedWheelTimerLite {

    public static final class TimerHandle {
        private final Runnable task;
        private long remainingRounds;
        private boolean cancelled;

        private TimerHandle(Runnable task, long remainingRounds) {
            this.task = task;
            this.remainingRounds = remainingRounds;
        }

        public void cancel() {
            this.cancelled = true;
        }

        public boolean isCancelled() {
            return cancelled;
        }
    }

    private final long tickDurationMs;
    private final int wheelSize;
    private final List<LinkedList<TimerHandle>> buckets;
    private long currentTick = 0;

    public HashedWheelTimerLite(long tickDurationMs, int wheelSize) {
        if (tickDurationMs <= 0 || wheelSize <= 0) {
            throw new IllegalArgumentException("tickDurationMs and wheelSize must be > 0");
        }
        this.tickDurationMs = tickDurationMs;
        this.wheelSize = wheelSize;
        this.buckets = new ArrayList<>(wheelSize);
        for (int i = 0; i < wheelSize; i++) {
            buckets.add(new LinkedList<>());
        }
    }

    public synchronized TimerHandle schedule(long delayMs, Runnable task) {
        Objects.requireNonNull(task, "task must not be null");
        long ticks = Math.max(1L, (delayMs + tickDurationMs - 1) / tickDurationMs);
        long targetTick = currentTick + ticks;
        int slot = (int) (targetTick % wheelSize);
        long rounds = (ticks - 1) / wheelSize;
        TimerHandle handle = new TimerHandle(task, rounds);
        buckets.get(slot).add(handle);
        return handle;
    }

    public int advanceTicks(long ticks) {
        if (ticks < 0) throw new IllegalArgumentException("ticks must be >= 0");
        int fired = 0;
        for (long i = 0; i < ticks; i++) {
            List<Runnable> due = new ArrayList<>();
            synchronized (this) {
                currentTick++;
                int slot = (int) (currentTick % wheelSize);
                Iterator<TimerHandle> it = buckets.get(slot).iterator();
                while (it.hasNext()) {
                    TimerHandle h = it.next();
                    if (h.cancelled) {
                        it.remove();
                    } else if (h.remainingRounds == 0) {
                        due.add(h.task);
                        it.remove();
                    } else {
                        h.remainingRounds--;
                    }
                }
            }
            for (Runnable r : due) {
                r.run();
                fired++;
            }
        }
        return fired;
    }

    public synchronized long currentTick() {
        return currentTick;
    }
}
