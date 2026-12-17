package com.msp.obs.poolprobe;

import java.util.Objects;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Pure Java ThreadPoolExecutor saturation probe.
 * Computes active worker utilization ratio, bounded queue fill ratio, and HEALTHY / WARNING / CRITICAL status.
 */
public final class ThreadPoolSaturationProbe {

    public enum SaturationLevel { HEALTHY, WARNING, CRITICAL }

    public record SaturationSnapshot(
            int activeThreads,
            int maxPoolSize,
            int queuedTasks,
            int queueCapacity,
            double workerUtilization,
            double queueFillRatio,
            SaturationLevel level
    ) {}

    private final double warningThreshold;
    private final double criticalThreshold;

    public ThreadPoolSaturationProbe(double warningThreshold, double criticalThreshold) {
        if (warningThreshold <= 0.0 || criticalThreshold <= warningThreshold || criticalThreshold > 1.0) {
            throw new IllegalArgumentException("Require 0 < warningThreshold < criticalThreshold <= 1.0");
        }
        this.warningThreshold = warningThreshold;
        this.criticalThreshold = criticalThreshold;
    }

    public ThreadPoolSaturationProbe() {
        this(0.75, 0.90);
    }

    public SaturationSnapshot inspect(ThreadPoolExecutor executor) {
        Objects.requireNonNull(executor, "executor");
        int active = executor.getActiveCount();
        int maxPool = Math.max(1, executor.getMaximumPoolSize());
        int queued = executor.getQueue().size();
        int remaining = executor.getQueue().remainingCapacity();
        int capacity = remaining == Integer.MAX_VALUE ? Integer.MAX_VALUE : queued + remaining;
        return evaluate(active, maxPool, queued, capacity);
    }

    public SaturationSnapshot evaluate(int activeThreads, int maxPoolSize, int queuedTasks, int queueCapacity) {
        double workerUtil = maxPoolSize <= 0 ? 0.0 : Math.min(1.0, (double) activeThreads / maxPoolSize);
        double queueRatio = (queueCapacity <= 0 || queueCapacity == Integer.MAX_VALUE)
                ? 0.0
                : Math.min(1.0, (double) queuedTasks / queueCapacity);
        double peak = Math.max(workerUtil, queueRatio);
        SaturationLevel level;
        if (peak >= criticalThreshold) level = SaturationLevel.CRITICAL;
        else if (peak >= warningThreshold) level = SaturationLevel.WARNING;
        else level = SaturationLevel.HEALTHY;

        return new SaturationSnapshot(activeThreads, maxPoolSize, queuedTasks, queueCapacity, workerUtil, queueRatio, level);
    }
}
