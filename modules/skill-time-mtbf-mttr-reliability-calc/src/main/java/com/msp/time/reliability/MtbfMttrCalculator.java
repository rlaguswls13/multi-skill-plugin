package com.msp.time.reliability;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Computes Mean Time Between Failures (MTBF), Mean Time To Recovery (MTTR),
 * and availability percentage from incident outage intervals within an observation window.
 */
public final class MtbfMttrCalculator {

    public record Outage(Instant startedAt, Instant recoveredAt) {
        public Outage {
            Objects.requireNonNull(startedAt, "startedAt must not be null");
            Objects.requireNonNull(recoveredAt, "recoveredAt must not be null");
            if (recoveredAt.isBefore(startedAt)) {
                throw new IllegalArgumentException("recoveredAt must not be before startedAt");
            }
        }

        public Duration duration() {
            return Duration.between(startedAt, recoveredAt);
        }
    }

    public record ReliabilityMetrics(
            int incidentCount,
            Duration totalDowntime,
            Duration mttr,
            Duration mtbf,
            double availabilityRatio) {}

    private MtbfMttrCalculator() {
    }

    public static ReliabilityMetrics calculate(Duration observationWindow, List<Outage> outages) {
        Objects.requireNonNull(observationWindow, "observationWindow must not be null");
        Objects.requireNonNull(outages, "outages must not be null");
        if (observationWindow.isZero() || observationWindow.isNegative()) {
            throw new IllegalArgumentException("observationWindow must be > 0");
        }
        if (outages.isEmpty()) {
            return new ReliabilityMetrics(0, Duration.ZERO, Duration.ZERO, observationWindow, 1.0);
        }
        long totalDownMs = 0L;
        for (Outage o : outages) {
            totalDownMs += o.duration().toMillis();
        }
        long windowMs = observationWindow.toMillis();
        long clampedDown = Math.min(totalDownMs, windowMs);
        long uptimeMs = windowMs - clampedDown;
        int n = outages.size();
        Duration mttr = Duration.ofMillis(clampedDown / n);
        Duration mtbf = Duration.ofMillis(uptimeMs / n);
        double availability = (double) uptimeMs / windowMs;
        return new ReliabilityMetrics(n, Duration.ofMillis(clampedDown), mttr, mtbf, availability);
    }
}
