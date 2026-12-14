package com.msp.test.loadgen;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Open-loop constant-rate arrival load generator tracking both service time and coordinated-omission-corrected response latency (Pure Java 21).
 */
public final class OpenLoopLoadGenerator {

    public record LoadReport(int totalRequests, int errors, long p50ServiceNanos, long p99ServiceNanos,
                             long p99CorrectedResponseNanos, double achievedRps) {
    }

    private OpenLoopLoadGenerator() {
    }

    /**
     * Runs an open-loop load profile against {@code target} with constant inter-arrival spacing.
     * Uses injectable {@code nanoClock} so tests can run deterministically without real sleeping.
     */
    public static LoadReport run(int requestCount, long intervalNanos, LongSupplier nanoClock, Runnable target) {
        if (requestCount < 1 || intervalNanos < 1) {
            throw new IllegalArgumentException("requestCount and intervalNanos must be >= 1");
        }
        Objects.requireNonNull(nanoClock, "nanoClock");
        Objects.requireNonNull(target, "target");

        long[] serviceLatencies = new long[requestCount];
        long[] correctedLatencies = new long[requestCount];
        int errors = 0;

        long startBase = nanoClock.getAsLong();
        for (int i = 0; i < requestCount; i++) {
            long scheduledAt = startBase + (i * intervalNanos);
            long actualStart = Math.max(scheduledAt, nanoClock.getAsLong());
            try {
                target.run();
            } catch (RuntimeException ex) {
                errors++;
            }
            long end = Math.max(actualStart, nanoClock.getAsLong());
            serviceLatencies[i] = end - actualStart;
            correctedLatencies[i] = end - scheduledAt; // includes queueing delay (no coordinated omission)
        }

        long totalElapsed = Math.max(1L, nanoClock.getAsLong() - startBase);
        Arrays.sort(serviceLatencies);
        Arrays.sort(correctedLatencies);

        long p50 = serviceLatencies[requestCount / 2];
        long p99 = serviceLatencies[Math.min(requestCount - 1, (int) Math.ceil(requestCount * 0.99) - 1)];
        long p99Corr = correctedLatencies[Math.min(requestCount - 1, (int) Math.ceil(requestCount * 0.99) - 1)];
        double rps = (requestCount * 1_000_000_000.0) / totalElapsed;
        return new LoadReport(requestCount, errors, p50, p99, p99Corr, rps);
    }
}
