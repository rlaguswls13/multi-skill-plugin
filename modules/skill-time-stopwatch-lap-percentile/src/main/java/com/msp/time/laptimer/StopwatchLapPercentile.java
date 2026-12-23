package com.msp.time.laptimer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Multi-lap stopwatch recording named/unnamed lap durations with min/max/avg/P50/P95/P99 statistics.
 */
public final class StopwatchLapPercentile {

    public record Lap(String label, long durationNanos) {
    }

    public record LapStats(int count, long totalNanos, long minNanos, long maxNanos,
                           double meanNanos, long p50Nanos, long p95Nanos, long p99Nanos) {
    }

    private final LongSupplier nanoClock;
    private long lastMarkNanos;
    private final List<Lap> laps = new ArrayList<>();

    public StopwatchLapPercentile(LongSupplier nanoClock) {
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        this.lastMarkNanos = nanoClock.getAsLong();
    }

    public static StopwatchLapPercentile startSystem() {
        return new StopwatchLapPercentile(System::nanoTime);
    }

    public synchronized Lap lap(String label) {
        long now = nanoClock.getAsLong();
        long delta = Math.max(0L, now - lastMarkNanos);
        lastMarkNanos = now;
        Lap l = new Lap(label == null ? "lap-" + (laps.size() + 1) : label, delta);
        laps.add(l);
        return l;
    }

    public synchronized List<Lap> laps() {
        return List.copyOf(laps);
    }

    public synchronized LapStats summary() {
        if (laps.isEmpty()) {
            return new LapStats(0, 0, 0, 0, 0.0, 0, 0, 0);
        }
        long[] sorted = new long[laps.size()];
        long total = 0;
        for (int i = 0; i < laps.size(); i++) {
            sorted[i] = laps.get(i).durationNanos();
            total += sorted[i];
        }
        Arrays.sort(sorted);
        return new LapStats(
                sorted.length,
                total,
                sorted[0],
                sorted[sorted.length - 1],
                (double) total / sorted.length,
                percentile(sorted, 0.50),
                percentile(sorted, 0.95),
                percentile(sorted, 0.99)
        );
    }

    private static long percentile(long[] sorted, double p) {
        int idx = (int) Math.ceil(p * sorted.length) - 1;
        idx = Math.max(0, Math.min(sorted.length - 1, idx));
        return sorted[idx];
    }
}
