package com.msp.math.dtw;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 Dynamic Time Warping (DTW) distance calculator with optional Sakoe-Chiba band constraint.
 */
public final class DynamicTimeWarpingDistance {

    private DynamicTimeWarpingDistance() {
    }

    public static double distance(double[] a, double[] b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        return distanceWithBand(a, b, Math.max(a.length, b.length));
    }

    public static double distanceWithBand(double[] a, double[] b, int bandWidth) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        int n = a.length;
        int m = b.length;
        if (n == 0 && m == 0) return 0.0;
        if (n == 0 || m == 0) return Double.POSITIVE_INFINITY;
        int w = Math.max(bandWidth, Math.abs(n - m));
        double[][] dp = new double[n + 1][m + 1];
        for (double[] row : dp) Arrays.fill(row, Double.POSITIVE_INFINITY);
        dp[0][0] = 0.0;
        for (int i = 1; i <= n; i++) {
            int jStart = Math.max(1, i - w);
            int jEnd = Math.min(m, i + w);
            for (int j = jStart; j <= jEnd; j++) {
                double cost = Math.abs(a[i - 1] - b[j - 1]);
                double bestPrev = Math.min(dp[i - 1][j], Math.min(dp[i][j - 1], dp[i - 1][j - 1]));
                dp[i][j] = cost + bestPrev;
            }
        }
        return dp[n][m];
    }
}
