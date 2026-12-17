package com.msp.prob.spearman;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Pure Java Spearman rank correlation coefficient calculator with fractional (average) tie ranking.
 */
public final class SpearmanRankCorrelation {

    private SpearmanRankCorrelation() {
    }

    public static double[] rank(double[] values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException("values must not be empty");
        }
        int n = values.length;
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, Comparator.comparingDouble(i -> values[i]));

        double[] ranks = new double[n];
        int i = 0;
        while (i < n) {
            int j = i;
            while (j + 1 < n && Double.compare(values[idx[j + 1]], values[idx[i]]) == 0) {
                j++;
            }
            double avgRank = (i + j) / 2.0 + 1.0;
            for (int k = i; k <= j; k++) {
                ranks[idx[k]] = avgRank;
            }
            i = j + 1;
        }
        return ranks;
    }

    public static double correlation(double[] x, double[] y) {
        if (x == null || y == null || x.length != y.length || x.length < 2) {
            throw new IllegalArgumentException("x and y must have equal length >= 2");
        }
        double[] rx = rank(x);
        double[] ry = rank(y);
        int n = rx.length;
        double meanX = 0.0, meanY = 0.0;
        for (int i = 0; i < n; i++) {
            meanX += rx[i];
            meanY += ry[i];
        }
        meanX /= n;
        meanY /= n;

        double num = 0.0, denX = 0.0, denY = 0.0;
        for (int i = 0; i < n; i++) {
            double dx = rx[i] - meanX;
            double dy = ry[i] - meanY;
            num += dx * dy;
            denX += dx * dx;
            denY += dy * dy;
        }
        if (denX == 0.0 || denY == 0.0) {
            return 0.0;
        }
        return num / Math.sqrt(denX * denY);
    }
}
