package com.msp.cloud.rollout;

/**
 * Result of a gradual rollout evaluation for a single {@code (experimentKey, userId)} pair.
 *
 * @param included            whether the user falls within the rollout threshold
 * @param bucket              deterministic bucket in {@code [0, 10000)}
 * @param thresholdBasisPoints rollout threshold in basis points {@code [0, 10000]}
 */
public record RolloutDecision(boolean included, int bucket, int thresholdBasisPoints) {

    /**
     * Returns the user's bucket expressed as a percentage in {@code [0.00, 99.99]}.
     */
    public double bucketPercent() {
        return bucket / 100.0;
    }
}
