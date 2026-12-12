package com.msp.conc.littlelaw;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Thread-safe Little's Law ({@code L = lambda * W}) concurrency, thread-pool, and queue capacity estimator.
 *
 * <p>Supports both stateless analytical calculations and real-time rolling-window telemetry estimation
 * with an injectable monotonic clock.
 */
public final class LittleLawCapacityEstimator {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private final long windowNanos;
    private final double latencyAlpha;
    private final double headroomFactor;
    private final double targetUtilization;
    private final Duration burstWindow;
    private final LongSupplier nanoClock;

    private final Deque<Long> arrivalTimestamps = new ArrayDeque<>();
    private double ewmaLatencyNanos;
    private boolean hasLatencySample;
    private long totalRecordedRequests;

    public LittleLawCapacityEstimator(
            Duration observationWindow,
            double headroomFactor,
            double targetUtilization,
            Duration burstWindow
    ) {
        this(observationWindow, 0.2, headroomFactor, targetUtilization, burstWindow, System::nanoTime);
    }

    public LittleLawCapacityEstimator(
            Duration observationWindow,
            double latencyAlpha,
            double headroomFactor,
            double targetUtilization,
            Duration burstWindow,
            LongSupplier nanoClock
    ) {
        Objects.requireNonNull(observationWindow, "observationWindow must not be null");
        Objects.requireNonNull(burstWindow, "burstWindow must not be null");
        Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        if (observationWindow.isZero() || observationWindow.isNegative()) {
            throw new IllegalArgumentException("observationWindow must be positive, got: " + observationWindow);
        }
        if (!Double.isFinite(latencyAlpha) || latencyAlpha <= 0.0 || latencyAlpha > 1.0) {
            throw new IllegalArgumentException("latencyAlpha must be in (0.0, 1.0], got: " + latencyAlpha);
        }
        validateHeadroom(headroomFactor);
        validateTargetUtilization(targetUtilization);
        if (burstWindow.isNegative()) {
            throw new IllegalArgumentException("burstWindow must be >= 0, got: " + burstWindow);
        }
        this.windowNanos = observationWindow.toNanos();
        this.latencyAlpha = latencyAlpha;
        this.headroomFactor = headroomFactor;
        this.targetUtilization = targetUtilization;
        this.burstWindow = burstWindow;
        this.nanoClock = nanoClock;
    }

    // --- Stateless Little's Law Calculations ---

    /**
     * Computes mean concurrency {@code L = lambda * W}.
     */
    public static double estimateConcurrency(double arrivalRatePerSecond, Duration averageLatency) {
        validateNonNegativeRate(arrivalRatePerSecond);
        validateNonNegativeDuration(averageLatency, "averageLatency");
        return arrivalRatePerSecond * (averageLatency.toNanos() / NANOS_PER_SECOND);
    }

    /**
     * Computes sustainable arrival rate {@code lambda = L / W}.
     */
    public static double estimateArrivalRate(double concurrency, Duration averageLatency) {
        if (!Double.isFinite(concurrency) || concurrency < 0.0) {
            throw new IllegalArgumentException("concurrency must be >= 0, got: " + concurrency);
        }
        Objects.requireNonNull(averageLatency, "averageLatency must not be null");
        if (averageLatency.isZero() || averageLatency.isNegative()) {
            throw new IllegalArgumentException("averageLatency must be positive, got: " + averageLatency);
        }
        return concurrency / (averageLatency.toNanos() / NANOS_PER_SECOND);
    }

    /**
     * Computes expected average latency {@code W = L / lambda}.
     */
    public static Duration estimateLatency(double concurrency, double arrivalRatePerSecond) {
        if (!Double.isFinite(concurrency) || concurrency < 0.0) {
            throw new IllegalArgumentException("concurrency must be >= 0, got: " + concurrency);
        }
        if (!Double.isFinite(arrivalRatePerSecond) || arrivalRatePerSecond <= 0.0) {
            throw new IllegalArgumentException("arrivalRatePerSecond must be > 0, got: " + arrivalRatePerSecond);
        }
        long nanos = Math.round((concurrency / arrivalRatePerSecond) * NANOS_PER_SECOND);
        return Duration.ofNanos(nanos);
    }

    /**
     * Computes full capacity recommendations with default 80% target utilization and 1-second burst buffer.
     */
    public static CapacityEstimate estimateCapacity(
            double arrivalRatePerSecond,
            Duration averageLatency,
            double headroomFactor
    ) {
        return estimateCapacity(arrivalRatePerSecond, averageLatency, headroomFactor, 0.8, Duration.ofSeconds(1));
    }

    /**
     * Computes concurrency, thread-pool, and queue capacity recommendations using Little's Law.
     */
    public static CapacityEstimate estimateCapacity(
            double arrivalRatePerSecond,
            Duration averageLatency,
            double headroomFactor,
            double targetUtilization,
            Duration burstWindow
    ) {
        validateNonNegativeRate(arrivalRatePerSecond);
        validateNonNegativeDuration(averageLatency, "averageLatency");
        validateHeadroom(headroomFactor);
        validateTargetUtilization(targetUtilization);
        validateNonNegativeDuration(burstWindow, "burstWindow");

        double avgLatencySeconds = averageLatency.toNanos() / NANOS_PER_SECOND;
        double meanConcurrency = arrivalRatePerSecond * avgLatencySeconds;
        int recommendedConcurrency = (meanConcurrency == 0.0)
                ? 0
                : Math.max(1, (int) Math.ceil(meanConcurrency * headroomFactor));
        int recommendedThreads = (meanConcurrency == 0.0)
                ? 0
                : Math.max(recommendedConcurrency, (int) Math.ceil((meanConcurrency * headroomFactor) / targetUtilization));
        double burstSeconds = burstWindow.toNanos() / NANOS_PER_SECOND;
        int recommendedQueue = (arrivalRatePerSecond == 0.0 || burstSeconds == 0.0)
                ? 0
                : Math.max(1, (int) Math.ceil(arrivalRatePerSecond * burstSeconds * headroomFactor));

        return new CapacityEstimate(
                arrivalRatePerSecond,
                avgLatencySeconds,
                meanConcurrency,
                headroomFactor,
                targetUtilization,
                recommendedConcurrency,
                recommendedThreads,
                recommendedQueue
        );
    }

    // --- Real-Time Rolling-Window Estimator ---

    /**
     * Records a completed request with its observed latency at the current clock timestamp.
     */
    public synchronized void recordRequest(Duration latency) {
        validateNonNegativeDuration(latency, "latency");
        long now = nanoClock.getAsLong();
        pruneOldArrivals(now);
        arrivalTimestamps.addLast(now);
        totalRecordedRequests++;

        double sampleNanos = latency.toNanos();
        if (!hasLatencySample) {
            ewmaLatencyNanos = sampleNanos;
            hasLatencySample = true;
        } else {
            ewmaLatencyNanos = latencyAlpha * sampleNanos + (1.0 - latencyAlpha) * ewmaLatencyNanos;
        }
    }

    /**
     * Computes the real-time {@link CapacityEstimate} from the active observation window.
     */
    public synchronized CapacityEstimate currentEstimate() {
        long now = nanoClock.getAsLong();
        pruneOldArrivals(now);
        double windowSeconds = windowNanos / NANOS_PER_SECOND;
        double arrivalRate = arrivalTimestamps.size() / windowSeconds;
        Duration avgLatency = hasLatencySample ? Duration.ofNanos(Math.round(ewmaLatencyNanos)) : Duration.ZERO;
        return estimateCapacity(arrivalRate, avgLatency, headroomFactor, targetUtilization, burstWindow);
    }

    public synchronized int activeWindowCount() {
        pruneOldArrivals(nanoClock.getAsLong());
        return arrivalTimestamps.size();
    }

    public synchronized long totalRecordedRequests() {
        return totalRecordedRequests;
    }

    private void pruneOldArrivals(long nowNanos) {
        long cutoff = nowNanos - windowNanos;
        while (!arrivalTimestamps.isEmpty() && arrivalTimestamps.peekFirst() < cutoff) {
            arrivalTimestamps.pollFirst();
        }
    }

    private static void validateNonNegativeRate(double rate) {
        if (!Double.isFinite(rate) || rate < 0.0) {
            throw new IllegalArgumentException("arrivalRatePerSecond must be >= 0, got: " + rate);
        }
    }

    private static void validateNonNegativeDuration(Duration d, String name) {
        Objects.requireNonNull(d, name + " must not be null");
        if (d.isNegative()) {
            throw new IllegalArgumentException(name + " must be >= 0, got: " + d);
        }
    }

    private static void validateHeadroom(double headroomFactor) {
        if (!Double.isFinite(headroomFactor) || headroomFactor < 1.0) {
            throw new IllegalArgumentException("headroomFactor must be >= 1.0, got: " + headroomFactor);
        }
    }

    private static void validateTargetUtilization(double targetUtilization) {
        if (!Double.isFinite(targetUtilization) || targetUtilization <= 0.0 || targetUtilization > 1.0) {
            throw new IllegalArgumentException("targetUtilization must be in (0.0, 1.0], got: " + targetUtilization);
        }
    }
}
