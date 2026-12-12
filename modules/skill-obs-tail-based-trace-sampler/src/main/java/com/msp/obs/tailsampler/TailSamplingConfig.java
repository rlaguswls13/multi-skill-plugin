package com.msp.obs.tailsampler;

/**
 * Policy configuration for {@link TailBasedTraceSampler}.
 */
public record TailSamplingConfig(
        long maxDurationMs,
        double fallbackSampleRate,
        boolean keepOnError
) {
    public TailSamplingConfig {
        if (maxDurationMs <= 0) {
            throw new IllegalArgumentException("maxDurationMs must be > 0, got: " + maxDurationMs);
        }
        if (!Double.isFinite(fallbackSampleRate) || fallbackSampleRate < 0.0 || fallbackSampleRate > 1.0) {
            throw new IllegalArgumentException(
                    "fallbackSampleRate must be finite and in [0.0, 1.0], got: " + fallbackSampleRate);
        }
    }

    public static TailSamplingConfig of(long maxDurationMs, double fallbackSampleRate) {
        return new TailSamplingConfig(maxDurationMs, fallbackSampleRate, true);
    }
}
