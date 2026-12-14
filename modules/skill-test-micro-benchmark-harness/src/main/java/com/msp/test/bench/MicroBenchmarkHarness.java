package com.msp.test.bench;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Lightweight zero-dependency micro-benchmark harness with warmup, volatile blackhole, and ns/op percentile reporting (Pure Java 21).
 */
public final class MicroBenchmarkHarness {

    public record BenchmarkResult(String name, int measuredIterations, long minNanos,
                                  long medianNanos, long p95Nanos, double meanNanos, double opsPerSecond) {
    }

    private static volatile Object blackholeSink;

    private MicroBenchmarkHarness() {
    }

    public static void consume(Object value) {
        blackholeSink = value;
    }

    public static BenchmarkResult measure(String name, int warmupIterations, int measuredIterations, Supplier<?> operation) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(operation, "operation");
        if (warmupIterations < 0 || measuredIterations < 1) {
            throw new IllegalArgumentException("warmup >= 0 and measured >= 1 required");
        }
        for (int i = 0; i < warmupIterations; i++) {
            blackholeSink = operation.get();
        }
        long[] samples = new long[measuredIterations];
        long total = 0;
        for (int i = 0; i < measuredIterations; i++) {
            long t0 = System.nanoTime();
            blackholeSink = operation.get();
            long dt = Math.max(1L, System.nanoTime() - t0);
            samples[i] = dt;
            total += dt;
        }
        Arrays.sort(samples);
        long min = samples[0];
        long median = samples[measuredIterations / 2];
        long p95 = samples[Math.min(measuredIterations - 1, (int) Math.ceil(measuredIterations * 0.95) - 1)];
        double mean = (double) total / measuredIterations;
        double opsPerSec = 1_000_000_000.0 / mean;
        return new BenchmarkResult(name, measuredIterations, min, median, p95, mean, opsPerSec);
    }
}
