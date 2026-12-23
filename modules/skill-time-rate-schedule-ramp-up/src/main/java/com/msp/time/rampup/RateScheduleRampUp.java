package com.msp.time.rampup;

import java.time.Duration;
import java.time.Instant;

/**
 * Pure Java 21 smooth load/traffic ramp-up rate scheduler (LINEAR, EXPONENTIAL, STEP) for warm-up and canary scaling.
 */
public final class RateScheduleRampUp {

    public enum Curve { LINEAR, EXPONENTIAL, STEP }

    private final double startRate;
    private final double targetRate;
    private final Duration rampDuration;
    private final Curve curve;
    private final int steps;

    public RateScheduleRampUp(double startRate, double targetRate, Duration rampDuration, Curve curve, int steps) {
        if (startRate < 0 || targetRate < startRate || rampDuration == null || rampDuration.isNegative() || rampDuration.isZero()) {
            throw new IllegalArgumentException("Invalid ramp-up parameters");
        }
        if (curve == Curve.STEP && steps <= 0) {
            throw new IllegalArgumentException("Step count must be positive");
        }
        this.startRate = startRate;
        this.targetRate = targetRate;
        this.rampDuration = rampDuration;
        this.curve = curve;
        this.steps = Math.max(1, steps);
    }

    public double rateAt(Instant startTime, Instant now) {
        if (now.isBefore(startTime)) return startRate;
        long elapsedMs = Duration.between(startTime, now).toMillis();
        long totalMs = rampDuration.toMillis();
        if (elapsedMs >= totalMs) return targetRate;
        double progress = (double) elapsedMs / totalMs;
        double factor = switch (curve) {
            case LINEAR -> progress;
            case EXPONENTIAL -> (Math.expm1(progress * 3.0)) / Math.expm1(3.0);
            case STEP -> Math.floor(progress * steps) / steps;
        };
        return startRate + (targetRate - startRate) * factor;
    }

    public boolean isComplete(Instant startTime, Instant now) {
        return !now.isBefore(startTime.plus(rampDuration));
    }
}
