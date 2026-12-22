package com.msp.math.svdlite;

import java.util.Arrays;

/**
 * Lightweight truncated rank-{@code k} Singular Value Decomposition ({@code A ≈ U * diag(S) * V^T})
 * using power iteration with Hotelling deflation, suited for dimensionality reduction and collaborative filtering.
 */
public final class LowRankSvdApproximator {

    public record SvdResult(double[][] u, double[] singularValues, double[][] v) {
        public double[][] reconstruct() {
            int m = u.length;
            int n = v.length;
            int k = singularValues.length;
            double[][] out = new double[m][n];
            for (int r = 0; r < k; r++) {
                double s = singularValues[r];
                for (int i = 0; i < m; i++) {
                    for (int j = 0; j < n; j++) {
                        out[i][j] += s * u[i][r] * v[j][r];
                    }
                }
            }
            return out;
        }
    }

    private LowRankSvdApproximator() {}

    public static SvdResult decompose(double[][] matrix, int rank, int maxIterations) {
        if (matrix == null || matrix.length == 0 || matrix[0].length == 0) {
            throw new IllegalArgumentException("Matrix cannot be empty");
        }
        int m = matrix.length;
        int n = matrix[0].length;
        int k = Math.min(rank, Math.min(m, n));
        if (k <= 0) {
            throw new IllegalArgumentException("rank must be positive");
        }
        double[][] residual = new double[m][n];
        for (int i = 0; i < m; i++) residual[i] = Arrays.copyOf(matrix[i], n);

        double[][] uMat = new double[m][k];
        double[][] vMat = new double[n][k];
        double[] sigmas = new double[k];

        for (int comp = 0; comp < k; comp++) {
            double[] v = new double[n];
            for (int j = 0; j < n; j++) v[j] = 1.0 + 0.1 * ((j + comp) % 5);
            normalize(v);

            double[] u = new double[m];
            double sigma = 0.0;
            for (int iter = 0; iter < maxIterations; iter++) {
                // u = residual * v
                for (int i = 0; i < m; i++) {
                    double s = 0.0;
                    for (int j = 0; j < n; j++) s += residual[i][j] * v[j];
                    u[i] = s;
                }
                sigma = normalize(u);
                if (sigma < 1e-14) break;
                // v = residual^T * u
                for (int j = 0; j < n; j++) {
                    double s = 0.0;
                    for (int i = 0; i < m; i++) s += residual[i][j] * u[i];
                    v[j] = s;
                }
                normalize(v);
            }
            sigmas[comp] = sigma;
            for (int i = 0; i < m; i++) uMat[i][comp] = u[i];
            for (int j = 0; j < n; j++) vMat[j][comp] = v[j];

            // Deflate residual -= sigma * u * v^T
            for (int i = 0; i < m; i++) {
                for (int j = 0; j < n; j++) {
                    residual[i][j] -= sigma * u[i] * v[j];
                }
            }
        }
        return new SvdResult(uMat, sigmas, vMat);
    }

    private static double normalize(double[] vec) {
        double ss = 0.0;
        for (double x : vec) ss += x * x;
        double norm = Math.sqrt(ss);
        if (norm > 1e-15) {
            for (int i = 0; i < vec.length; i++) vec[i] /= norm;
        }
        return norm;
    }
}
