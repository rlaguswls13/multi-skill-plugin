package com.msp.obs.goldensignals;

import java.util.Arrays;

/**
 * SRE Four Golden Signals aggregator: Latency (p50/p95/p99), Traffic, Error Rate, and Saturation (Pure Java 21).
 */
public final class GoldenSignalsAggregator {

    public record GoldenSnapshot(long totalRequests, long errorRequests, double errorRate,
                                 double p50Millis, double p95Millis, double p99Millis,
                                 double currentSaturation, double peakSaturation) {
    }

    private final double[] latencyRing;
    private int ringPos = 0;
    private int ringCount = 0;
    private long totalRequests = 0;
    private long errorRequests = 0;
    private double currentSaturation = 0.0;
    private double peakSaturation = 0.0;

    public GoldenSignalsAggregator(int latencySampleCapacity) {
        if (latencySampleCapacity < 10) {
            throw new IllegalArgumentException("latencySampleCapacity must be >= 10");
        }
        this.latencyRing = new double[latencySampleCapacity];
    }

    public synchronized void recordRequest(double latencyMillis, boolean isError) {
        if (latencyMillis < 0) throw new IllegalArgumentException("latencyMillis must be >= 0");
        totalRequests++;
        if (isError) errorRequests++;
        latencyRing[ringPos] = latencyMillis;
        ringPos = (ringPos + 1) % latencyRing.length;
        if (ringCount < latencyRing.length) ringCount++;
    }

    public synchronized void recordSaturation(double ratio) {
        if (ratio < 0.0) throw new IllegalArgumentException("saturation ratio must be >= 0");
        this.currentSaturation = ratio;
        if (ratio > this.peakSaturation) this.peakSaturation = ratio;
    }

    public synchronized GoldenSnapshot snapshot() {
        double errRate = totalRequests == 0 ? 0.0 : (double) errorRequests / totalRequests;
        if (ringCount == 0) {
            return new GoldenSnapshot(totalRequests, errorRequests, errRate, 0, 0, 0,
                    currentSaturation, peakSaturation);
        }
        double[] sorted = Arrays.copyOf(latencyRing, ringCount);
        Arrays.sort(sorted);
        return new GoldenSnapshot(
                totalRequests, errorRequests, errRate,
                percentile(sorted, 0.50),
                percentile(sorted, 0.95),
                percentile(sorted, 0.99),
                currentSaturation, peakSaturation
        );
    }

    private static double percentile(double[] sorted, double p) {
        int idx = (int) Math.ceil(p * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }
}
