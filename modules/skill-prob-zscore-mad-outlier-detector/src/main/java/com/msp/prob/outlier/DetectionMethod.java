package com.msp.prob.outlier;

/**
 * Statistical anomaly detection method.
 */
public enum DetectionMethod {
    /** Classical Z-Score: {@code (x - mean) / stdDev}. */
    Z_SCORE,
    /** Robust Modified Z-Score based on Median Absolute Deviation: {@code 0.6745 * (x - median) / MAD}. */
    MAD
}
