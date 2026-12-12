package com.msp.obs.headsampler;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.Objects;

/**
 * Deterministic traceId-hash head-based trace sampler combined with a per-second rate-limit cap
 * ({@code maxSamplesPerSecond}).
 *
 * <p>Uses SHA-256 of {@code traceId} mapped uniformly onto {@code [0.0, 1.0)} so every microservice
 * receiving the same {@code traceId} makes the exact same ratio decision without coordination,
 * while a thread-safe fixed-window per-second cap prevents trace ingestion storms.</p>
 */
public final class HeadBasedTraceSampler {

    private final double sampleRatio;
    private final int maxSamplesPerSecond;
    private final Clock clock;

    private long currentEpochSecond = Long.MIN_VALUE;
    private int samplesInCurrentSecond;

    public HeadBasedTraceSampler(double sampleRatio, int maxSamplesPerSecond) {
        this(sampleRatio, maxSamplesPerSecond, Clock.systemUTC());
    }

    public HeadBasedTraceSampler(double sampleRatio, int maxSamplesPerSecond, Clock clock) {
        if (!Double.isFinite(sampleRatio) || sampleRatio < 0.0 || sampleRatio > 1.0) {
            throw new IllegalArgumentException("sampleRatio must be finite and in [0.0, 1.0], got: " + sampleRatio);
        }
        if (maxSamplesPerSecond < 0) {
            throw new IllegalArgumentException("maxSamplesPerSecond must be >= 0, got: " + maxSamplesPerSecond);
        }
        this.sampleRatio = sampleRatio;
        this.maxSamplesPerSecond = maxSamplesPerSecond;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public HeadSamplingResult shouldSample(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        double hashRatio = computeHashRatio(traceId);
        long epochSecond = clock.instant().getEpochSecond();

        synchronized (this) {
            if (epochSecond != currentEpochSecond) {
                currentEpochSecond = epochSecond;
                samplesInCurrentSecond = 0;
            }

            if (sampleRatio <= 0.0 || (sampleRatio < 1.0 && hashRatio >= sampleRatio)) {
                return new HeadSamplingResult(
                        traceId, HeadSamplingDecision.DROPPED_BY_RATIO, hashRatio, epochSecond, samplesInCurrentSecond);
            }

            if (samplesInCurrentSecond < maxSamplesPerSecond) {
                samplesInCurrentSecond++;
                return new HeadSamplingResult(
                        traceId, HeadSamplingDecision.SAMPLED, hashRatio, epochSecond, samplesInCurrentSecond);
            }

            return new HeadSamplingResult(
                    traceId, HeadSamplingDecision.DROPPED_BY_RATE_LIMIT, hashRatio, epochSecond, samplesInCurrentSecond);
        }
    }

    /**
     * Deterministically maps a {@code traceId} to a uniform double in {@code [0.0, 1.0)}.
     */
    public static double computeHashRatio(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(traceId.getBytes(StandardCharsets.UTF_8));
            long bits = 0L;
            for (int i = 0; i < 8; i++) {
                bits = (bits << 8) | (hash[i] & 0xFFL);
            }
            return (bits >>> 11) * 0x1.0p-53;
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public double sampleRatio() {
        return sampleRatio;
    }

    public int maxSamplesPerSecond() {
        return maxSamplesPerSecond;
    }
}
