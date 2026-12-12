package com.msp.cloud.rollout;

/**
 * Represents a variant and its allocation weight in basis points (1 basis point = 0.01%).
 *
 * @param variantName       non-blank variant identifier (e.g., "control", "variant-a")
 * @param weightBasisPoints positive integer weight in {@code [1, 10000]}
 */
public record VariantWeight(String variantName, int weightBasisPoints) {

    public VariantWeight {
        if (variantName == null || variantName.isBlank()) {
            throw new IllegalArgumentException("variantName must not be blank");
        }
        if (weightBasisPoints <= 0 || weightBasisPoints > GradualRolloutHasher.TOTAL_BUCKETS) {
            throw new IllegalArgumentException(
                    "weightBasisPoints must be in [1, " + GradualRolloutHasher.TOTAL_BUCKETS + "], got: " + weightBasisPoints);
        }
    }

    /**
     * Creates a {@link VariantWeight} from a percentage in {@code (0.0, 100.0]}.
     */
    public static VariantWeight ofPercent(String variantName, double percentage) {
        if (Double.isNaN(percentage) || Double.isInfinite(percentage) || percentage <= 0.0 || percentage > 100.0) {
            throw new IllegalArgumentException("percentage must be in (0.0, 100.0], got: " + percentage);
        }
        int basisPoints = (int) Math.round(percentage * 100.0);
        if (basisPoints <= 0) {
            throw new IllegalArgumentException("percentage is too small for 0.01% granularity: " + percentage);
        }
        return new VariantWeight(variantName, basisPoints);
    }
}
