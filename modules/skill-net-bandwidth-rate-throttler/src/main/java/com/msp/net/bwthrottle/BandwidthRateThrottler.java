package com.msp.net.bwthrottle;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Pure Java byte-oriented token-bucket bandwidth throttler.
 * Computes non-blocking tryConsume decisions and exact wait nanoseconds for deterministic rate limiting.
 */
public final class BandwidthRateThrottler {

    private final long bytesPerSecond;
    private final long burstCapacityBytes;
    private final LongSupplier nanoClock;
    private double availableBytes;
    private long lastRefillNanos;

    public BandwidthRateThrottler(long bytesPerSecond, long burstCapacityBytes, LongSupplier nanoClock) {
        if (bytesPerSecond <= 0) throw new IllegalArgumentException("bytesPerSecond must be > 0");
        if (burstCapacityBytes <= 0) throw new IllegalArgumentException("burstCapacityBytes must be > 0");
        this.bytesPerSecond = bytesPerSecond;
        this.burstCapacityBytes = burstCapacityBytes;
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.availableBytes = burstCapacityBytes;
        this.lastRefillNanos = nanoClock.getAsLong();
    }

    public BandwidthRateThrottler(long bytesPerSecond, long burstCapacityBytes) {
        this(bytesPerSecond, burstCapacityBytes, System::nanoTime);
    }

    public synchronized boolean tryAcquire(long bytes) {
        validateBytes(bytes);
        refill();
        if (availableBytes >= bytes) {
            availableBytes -= bytes;
            return true;
        }
        return false;
    }

    /**
     * Reserves {@code bytes} and returns the required wait time in nanoseconds (0 if immediately available).
     */
    public synchronized long reserveAndComputeWaitNanos(long bytes) {
        validateBytes(bytes);
        refill();
        if (availableBytes >= bytes) {
            availableBytes -= bytes;
            return 0L;
        }
        double deficit = bytes - availableBytes;
        availableBytes -= bytes;
        return (long) Math.ceil((deficit / bytesPerSecond) * 1_000_000_000.0);
    }

    public synchronized double availableBytes() {
        refill();
        return availableBytes;
    }

    private void refill() {
        long now = nanoClock.getAsLong();
        long elapsed = now - lastRefillNanos;
        if (elapsed > 0) {
            double added = (elapsed / 1_000_000_000.0) * bytesPerSecond;
            availableBytes = Math.min(burstCapacityBytes, availableBytes + added);
            lastRefillNanos = now;
        }
    }

    private static void validateBytes(long bytes) {
        if (bytes <= 0) throw new IllegalArgumentException("bytes must be > 0");
    }
}
