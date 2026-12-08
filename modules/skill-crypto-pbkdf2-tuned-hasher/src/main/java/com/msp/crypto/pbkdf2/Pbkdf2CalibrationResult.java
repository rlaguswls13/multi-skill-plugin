package com.msp.crypto.pbkdf2;

/**
 * Result of self-tuning PBKDF2 iteration calibration for a target latency budget.
 */
public record Pbkdf2CalibrationResult(int recommendedIterations, long targetMillis, long measuredMillis) {

    public Pbkdf2CalibrationResult {
        if (recommendedIterations < Pbkdf2Config.MIN_ITERATIONS) {
            throw new IllegalArgumentException("recommendedIterations must be >= " + Pbkdf2Config.MIN_ITERATIONS);
        }
        if (targetMillis <= 0) {
            throw new IllegalArgumentException("targetMillis must be positive");
        }
        if (measuredMillis < 0) {
            throw new IllegalArgumentException("measuredMillis must be non-negative");
        }
    }

    public Pbkdf2Config toConfig() {
        return Pbkdf2Config.withIterations(recommendedIterations);
    }
}
