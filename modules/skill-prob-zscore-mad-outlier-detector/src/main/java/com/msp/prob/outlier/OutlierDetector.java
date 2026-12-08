package com.msp.prob.outlier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Zero-dependency outlier detector supporting both classical Z-Score and robust
 * Median Absolute Deviation (MAD) modified Z-Score (Iglewicz &amp; Hoaglin, 1993).
 *
 * <p>Modified Z-score formula: {@code M_i = 0.6745 * (x_i - median) / MAD}.
 * Because median and MAD have a 50% breakdown point, MAD detection remains accurate
 * even when extreme spikes distort the sample mean and standard deviation.
 */
public final class OutlierDetector {

    /** Consistency constant {@code Phi^-1(0.75) ~= 0.6745} for normal distributions. */
    public static final double MODIFIED_Z_CONSTANT = 0.6745;

    /** Mean Absolute Deviation fallback consistency constant {@code sqrt(pi / 2) ~= 1.253314}. */
    private static final double MEAN_AD_CONSTANT = 1.2533141373155001;

    /** Standard Z-score threshold (3 sigma). */
    public static final double DEFAULT_Z_THRESHOLD = 3.0;

    /** Iglewicz &amp; Hoaglin recommended modified Z-score threshold. */
    public static final double DEFAULT_MAD_THRESHOLD = 3.5;

    private OutlierDetector() {
    }

    /**
     * Detects outliers using Z-score with {@link #DEFAULT_Z_THRESHOLD} ({@code 3.0}).
     */
    public static OutlierReport detectByZScore(double[] values) {
        return detectByZScore(values, DEFAULT_Z_THRESHOLD);
    }

    /**
     * Detects outliers using classical Z-score {@code (x - mean) / populationStdDev}.
     *
     * @param values    non-empty array of finite observations
     * @param threshold positive threshold above which {@code |z| > threshold} is flagged
     */
    public static OutlierReport detectByZScore(double[] values, double threshold) {
        validateInputs(values, threshold);

        double mean = 0.0;
        double m2 = 0.0;
        for (int i = 0; i < values.length; i++) {
            double delta = values[i] - mean;
            mean += delta / (i + 1);
            double delta2 = values[i] - mean;
            m2 += delta * delta2;
        }
        double stdDev = Math.sqrt(Math.max(0.0, m2 / values.length));

        List<OutlierPoint> points = new ArrayList<>(values.length);
        for (int i = 0; i < values.length; i++) {
            double score = stdDev == 0.0 ? 0.0 : (values[i] - mean) / stdDev;
            boolean outlier = Math.abs(score) > threshold;
            points.add(new OutlierPoint(i, values[i], score, outlier));
        }
        return new OutlierReport(DetectionMethod.Z_SCORE, threshold, mean, stdDev, points);
    }

    /**
     * Detects outliers using robust MAD modified Z-score with {@link #DEFAULT_MAD_THRESHOLD} ({@code 3.5}).
     */
    public static OutlierReport detectByMad(double[] values) {
        return detectByMad(values, DEFAULT_MAD_THRESHOLD);
    }

    /**
     * Detects outliers using robust MAD modified Z-score:
     * {@code score = 0.6745 * (x - median) / MAD}.
     *
     * <p>When {@code MAD == 0} (more than half of observations are identical) and at least one
     * observation differs from the median, falls back to Mean Absolute Deviation
     * ({@code (x - median) / (1.253314 * meanAD)}) so spikes are still cleanly flagged without
     * division by zero.
     *
     * @param values    non-empty array of finite observations
     * @param threshold positive threshold above which {@code |score| > threshold} is flagged
     */
    public static OutlierReport detectByMad(double[] values, double threshold) {
        validateInputs(values, threshold);

        double med = median(values);
        double[] absDevs = new double[values.length];
        double sumAbsDev = 0.0;
        for (int i = 0; i < values.length; i++) {
            double dev = Math.abs(values[i] - med);
            absDevs[i] = dev;
            sumAbsDev += dev;
        }
        double mad = medianOfSorted(sortCopy(absDevs));
        double meanAd = sumAbsDev / values.length;

        List<OutlierPoint> points = new ArrayList<>(values.length);
        for (int i = 0; i < values.length; i++) {
            double score;
            if (mad > 0.0) {
                score = MODIFIED_Z_CONSTANT * (values[i] - med) / mad;
            } else if (meanAd > 0.0) {
                score = (values[i] - med) / (MEAN_AD_CONSTANT * meanAd);
            } else {
                score = 0.0;
            }
            boolean outlier = Math.abs(score) > threshold;
            points.add(new OutlierPoint(i, values[i], score, outlier));
        }
        return new OutlierReport(DetectionMethod.MAD, threshold, med, mad, points);
    }

    /**
     * Computes the exact median of a non-empty array of finite values without mutating the input.
     */
    public static double median(double[] values) {
        validateValues(values);
        return medianOfSorted(sortCopy(values));
    }

    /**
     * Computes the Median Absolute Deviation {@code median(|x_i - median(x)|)}.
     */
    public static double mad(double[] values) {
        validateValues(values);
        double med = median(values);
        double[] absDevs = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            absDevs[i] = Math.abs(values[i] - med);
        }
        Arrays.sort(absDevs);
        return medianOfSorted(absDevs);
    }

    private static double[] sortCopy(double[] values) {
        double[] copy = Arrays.copyOf(values, values.length);
        Arrays.sort(copy);
        return copy;
    }

    private static double medianOfSorted(double[] sorted) {
        int n = sorted.length;
        int mid = n / 2;
        if ((n & 1) == 1) {
            return sorted[mid];
        }
        return sorted[mid - 1] + (sorted[mid] - sorted[mid - 1]) / 2.0;
    }

    private static void validateInputs(double[] values, double threshold) {
        validateValues(values);
        if (!Double.isFinite(threshold) || threshold <= 0.0) {
            throw new IllegalArgumentException("threshold must be finite and > 0, got: " + threshold);
        }
    }

    private static void validateValues(double[] values) {
        Objects.requireNonNull(values, "values must not be null");
        if (values.length == 0) {
            throw new IllegalArgumentException("values must not be empty");
        }
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i])) {
                throw new IllegalArgumentException("values[" + i + "] must be finite, got: " + values[i]);
            }
        }
    }
}
