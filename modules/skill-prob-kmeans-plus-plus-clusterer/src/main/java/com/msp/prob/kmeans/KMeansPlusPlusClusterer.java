package com.msp.prob.kmeans;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Pure Java K-Means++ multi-dimensional Euclidean vector clusterer.
 */
public final class KMeansPlusPlusClusterer {

    public record ClusterResult(double[][] centroids, int[] assignments, double inertia) {}

    private KMeansPlusPlusClusterer() {
    }

    public static ClusterResult fit(List<double[]> points, int k, int maxIterations, Random random) {
        Objects.requireNonNull(points, "points must not be null");
        Objects.requireNonNull(random, "random must not be null");
        if (points.isEmpty() || k < 1 || k > points.size() || maxIterations < 1) {
            throw new IllegalArgumentException("Invalid points, k, or maxIterations");
        }
        int n = points.size();
        int dim = points.get(0).length;
        double[][] centroids = initPlusPlus(points, k, random);
        int[] assignments = new int[n];
        Arrays.fill(assignments, -1);

        for (int iter = 0; iter < maxIterations; iter++) {
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                int best = nearestCentroid(points.get(i), centroids);
                if (best != assignments[i]) {
                    assignments[i] = best;
                    changed = true;
                }
            }
            if (!changed) break;

            double[][] sums = new double[k][dim];
            int[] counts = new int[k];
            for (int i = 0; i < n; i++) {
                int c = assignments[i];
                counts[c]++;
                double[] p = points.get(i);
                for (int d = 0; d < dim; d++) {
                    sums[c][d] += p[d];
                }
            }
            for (int c = 0; c < k; c++) {
                if (counts[c] > 0) {
                    for (int d = 0; d < dim; d++) {
                        centroids[c][d] = sums[c][d] / counts[c];
                    }
                }
            }
        }

        double inertia = 0.0;
        for (int i = 0; i < n; i++) {
            inertia += sqDist(points.get(i), centroids[assignments[i]]);
        }
        return new ClusterResult(centroids, assignments, inertia);
    }

    private static double[][] initPlusPlus(List<double[]> points, int k, Random random) {
        int n = points.size();
        double[][] centroids = new double[k][];
        centroids[0] = points.get(random.nextInt(n)).clone();
        double[] minSqDist = new double[n];
        Arrays.fill(minSqDist, Double.POSITIVE_INFINITY);

        for (int c = 1; c < k; c++) {
            double total = 0.0;
            for (int i = 0; i < n; i++) {
                double d = sqDist(points.get(i), centroids[c - 1]);
                if (d < minSqDist[i]) minSqDist[i] = d;
                total += minSqDist[i];
            }
            double r = random.nextDouble() * total;
            double acc = 0.0;
            int chosen = n - 1;
            for (int i = 0; i < n; i++) {
                acc += minSqDist[i];
                if (acc >= r) {
                    chosen = i;
                    break;
                }
            }
            centroids[c] = points.get(chosen).clone();
        }
        return centroids;
    }

    private static int nearestCentroid(double[] p, double[][] centroids) {
        int best = 0;
        double bestD = Double.POSITIVE_INFINITY;
        for (int c = 0; c < centroids.length; c++) {
            double d = sqDist(p, centroids[c]);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    private static double sqDist(double[] a, double[] b) {
        double s = 0.0;
        for (int i = 0; i < a.length; i++) {
            double diff = a[i] - b[i];
            s += diff * diff;
        }
        return s;
    }
}
