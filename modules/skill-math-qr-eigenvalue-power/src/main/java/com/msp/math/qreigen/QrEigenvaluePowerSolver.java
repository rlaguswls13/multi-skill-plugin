package com.msp.math.qreigen;

import java.util.Arrays;

/**
 * Numerical linear algebra solver providing Householder QR decomposition ({@code A = Q * R})
 * and Power Iteration for computing the dominant eigenvalue and unit eigenvector.
 */
public final class QrEigenvaluePowerSolver {

    public record QrResult(double[][] q, double[][] r) {}

    public record EigenPair(double eigenvalue, double[] eigenvector, int iterations, boolean converged) {}

    private QrEigenvaluePowerSolver() {}

    public static QrResult decomposeQr(double[][] matrix) {
        if (matrix == null || matrix.length == 0 || matrix[0].length == 0) {
            throw new IllegalArgumentException("Matrix cannot be empty");
        }
        int m = matrix.length;
        int n = matrix[0].length;
        double[][] r = copy(matrix);
        double[][] q = identity(m);

        int steps = Math.min(m, n);
        for (int k = 0; k < steps; k++) {
            double normSq = 0.0;
            for (int i = k; i < m; i++) {
                normSq += r[i][k] * r[i][k];
            }
            double norm = Math.sqrt(normSq);
            if (norm < 1e-15) continue;

            double sign = r[k][k] >= 0 ? 1.0 : -1.0;
            double u0 = r[k][k] + sign * norm;
            double[] v = new double[m - k];
            v[0] = 1.0;
            double vNormSq = 1.0;
            for (int i = k + 1; i < m; i++) {
                v[i - k] = r[i][k] / u0;
                vNormSq += v[i - k] * v[i - k];
            }
            double beta = 2.0 / vNormSq;

            // Apply H = I - beta * v * v^T to R from left
            for (int j = k; j < n; j++) {
                double dot = 0.0;
                for (int i = k; i < m; i++) dot += v[i - k] * r[i][j];
                for (int i = k; i < m; i++) r[i][j] -= beta * dot * v[i - k];
            }
            // Accumulate Q = Q * H from right
            for (int i = 0; i < m; i++) {
                double dot = 0.0;
                for (int j = k; j < m; j++) dot += q[i][j] * v[j - k];
                for (int j = k; j < m; j++) q[i][j] -= beta * dot * v[j - k];
            }
        }
        return new QrResult(q, r);
    }

    public static EigenPair dominantEigen(double[][] squareMatrix, int maxIterations, double tolerance) {
        if (squareMatrix == null || squareMatrix.length == 0 || squareMatrix.length != squareMatrix[0].length) {
            throw new IllegalArgumentException("Requires non-empty square matrix");
        }
        int n = squareMatrix.length;
        double[] vec = new double[n];
        Arrays.fill(vec, 1.0 / Math.sqrt(n));
        double lambda = 0.0;
        boolean converged = false;
        int iter = 0;

        for (; iter < maxIterations; iter++) {
            double[] next = new double[n];
            for (int i = 0; i < n; i++) {
                double s = 0.0;
                for (int j = 0; j < n; j++) s += squareMatrix[i][j] * vec[j];
                next[i] = s;
            }
            double norm = 0.0;
            for (double v : next) norm += v * v;
            norm = Math.sqrt(norm);
            if (norm < 1e-15) {
                return new EigenPair(0.0, vec, iter + 1, true);
            }
            for (int i = 0; i < n; i++) next[i] /= norm;

            double newLambda = 0.0;
            for (int i = 0; i < n; i++) {
                double av = 0.0;
                for (int j = 0; j < n; j++) av += squareMatrix[i][j] * next[j];
                newLambda += next[i] * av;
            }
            vec = next;
            if (Math.abs(newLambda - lambda) < tolerance) {
                lambda = newLambda;
                converged = true;
                iter++;
                break;
            }
            lambda = newLambda;
        }
        return new EigenPair(lambda, vec, iter, converged);
    }

    private static double[][] copy(double[][] a) {
        double[][] out = new double[a.length][];
        for (int i = 0; i < a.length; i++) out[i] = Arrays.copyOf(a[i], a[i].length);
        return out;
    }

    private static double[][] identity(int n) {
        double[][] id = new double[n][n];
        for (int i = 0; i < n; i++) id[i][i] = 1.0;
        return id;
    }
}
