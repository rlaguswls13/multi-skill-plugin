package com.msp.prob.outlier;

import java.util.List;
import java.util.Objects;

/**
 * Immutable summary returned by {@link OutlierDetector}.
 *
 * @param method    detection method used ({@link DetectionMethod#Z_SCORE} or {@link DetectionMethod#MAD})
 * @param threshold positive score threshold above which points are flagged as outliers
 * @param center    mean (for Z-Score) or median (for MAD)
 * @param scale     population standard deviation (for Z-Score) or MAD (for MAD)
 * @param points    per-element evaluation results in original input order
 */
public record OutlierReport(
        DetectionMethod method,
        double threshold,
        double center,
        double scale,
        List<OutlierPoint> points
) {

    public OutlierReport {
        Objects.requireNonNull(method, "method must not be null");
        Objects.requireNonNull(points, "points must not be null");
        points = List.copyOf(points);
    }

    /**
     * Returns only the points flagged as outliers.
     */
    public List<OutlierPoint> outliers() {
        return points.stream().filter(OutlierPoint::outlier).toList();
    }

    /**
     * Returns only the non-outlier (inlier) points.
     */
    public List<OutlierPoint> inliers() {
        return points.stream().filter(p -> !p.outlier()).toList();
    }

    /**
     * Returns the total number of detected outliers.
     */
    public int outlierCount() {
        int count = 0;
        for (OutlierPoint p : points) {
            if (p.outlier()) {
                count++;
            }
        }
        return count;
    }
}
