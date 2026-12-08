package com.msp.prob.outlier;

/**
 * Evaluation result for a single observation in {@link OutlierReport}.
 *
 * @param index   original zero-based index in the input array
 * @param value   observed numeric value
 * @param score   computed Z-score or modified Z-score
 * @param outlier {@code true} when {@code |score| > threshold}
 */
public record OutlierPoint(int index, double value, double score, boolean outlier) {
}
