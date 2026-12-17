package com.msp.obs.allocrate;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Pure Java sliding-window allocation rate tracker (bytes/sec and MB/sec).
 */
public final class AllocationRateTracker {

    private record Sample(long nanos, long bytes) {}

    public record RateSnapshot(long bytesInWindow, double bytesPerSecond, double megabytesPerSecond) {}

    private final long windowNanos;
    private final LongSupplier nanoClock;
    private final Deque<Sample> samples = new ArrayDeque<>();
    private long windowBytes;

    public AllocationRateTracker(Duration window, LongSupplier nanoClock) {
        Objects.requireNonNull(window, "window");
        if (window.isZero() || window.isNegative()) throw new IllegalArgumentException("window must be > 0");
        this.windowNanos = window.toNanos();
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
    }

    public AllocationRateTracker(Duration window) {
        this(window, System::nanoTime);
    }

    public synchronized void recordAllocatedBytes(long bytes) {
        if (bytes < 0) throw new IllegalArgumentException("bytes must be >= 0");
        long now = nanoClock.getAsLong();
        prune(now);
        samples.addLast(new Sample(now, bytes));
        windowBytes += bytes;
    }

    public synchronized RateSnapshot snapshot() {
        prune(nanoClock.getAsLong());
        double seconds = windowNanos / 1_000_000_000.0;
        double bps = windowBytes / seconds;
        return new RateSnapshot(windowBytes, bps, bps / (1024.0 * 1024.0));
    }

    private void prune(long now) {
        long cutoff = now - windowNanos;
        while (!samples.isEmpty() && samples.peekFirst().nanos() < cutoff) {
            windowBytes -= samples.pollFirst().bytes();
        }
    }
}
