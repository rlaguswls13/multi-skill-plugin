package com.msp.test.rateprobe;

import java.util.Objects;
import java.util.function.LongPredicate;

/**
 * Pure Java 21 deterministic rate-limiter burst and sustained throughput verification prober.
 */
public final class RateLimitBurstProber {

    public record ProbeReport(int totalRequests, int allowed, int rejected, double allowRatio) {
        public boolean withinTolerance(int expectedAllowed, int tolerance) {
            return Math.abs(allowed - expectedAllowed) <= tolerance;
        }
    }

    private RateLimitBurstProber() {
    }

    /**
     * Sends {@code count} instantaneous requests at {@code startMillis} to measure burst capacity.
     */
    public static ProbeReport probeBurst(LongPredicate tryAcquireAtMillis, long startMillis, int count) {
        Objects.requireNonNull(tryAcquireAtMillis, "tryAcquireAtMillis must not be null");
        int allowed = 0;
        for (int i = 0; i < count; i++) {
            if (tryAcquireAtMillis.test(startMillis)) {
                allowed++;
            }
        }
        int rejected = count - allowed;
        double ratio = count == 0 ? 0.0 : (double) allowed / count;
        return new ProbeReport(count, allowed, rejected, ratio);
    }

    /**
     * Sends {@code count} evenly spaced requests separated by {@code intervalMillis}.
     */
    public static ProbeReport probeSustained(
            LongPredicate tryAcquireAtMillis, long startMillis, long intervalMillis, int count) {
        Objects.requireNonNull(tryAcquireAtMillis, "tryAcquireAtMillis must not be null");
        int allowed = 0;
        for (int i = 0; i < count; i++) {
            long ts = startMillis + (i * intervalMillis);
            if (tryAcquireAtMillis.test(ts)) {
                allowed++;
            }
        }
        int rejected = count - allowed;
        double ratio = count == 0 ? 0.0 : (double) allowed / count;
        return new ProbeReport(count, allowed, rejected, ratio);
    }
}
