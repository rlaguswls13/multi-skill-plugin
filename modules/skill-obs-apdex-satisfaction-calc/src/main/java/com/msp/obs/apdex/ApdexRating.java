package com.msp.obs.apdex;

/**
 * Standard Apdex satisfaction rating bands.
 */
public enum ApdexRating {
    EXCELLENT,
    GOOD,
    FAIR,
    POOR,
    UNACCEPTABLE;

    /**
     * Maps an Apdex score in {@code [0.0, 1.0]} to its standard rating band.
     */
    public static ApdexRating fromScore(double score) {
        if (!Double.isFinite(score) || score < 0.0 || score > 1.0) {
            throw new IllegalArgumentException("Apdex score must be in [0.0, 1.0]: " + score);
        }
        if (score >= 0.94) {
            return EXCELLENT;
        }
        if (score >= 0.85) {
            return GOOD;
        }
        if (score >= 0.70) {
            return FAIR;
        }
        if (score >= 0.50) {
            return POOR;
        }
        return UNACCEPTABLE;
    }
}
