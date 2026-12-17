package com.msp.math.decomp;

/**
 * Pure Java LU Decomposition (with partial pivoting) and Cholesky (L * L^T) Decomposition.
 */
public final class LuCholeskyDecomposition {

    private LuCholeskyDecomposition() {
    }

    /** Solves A * x = b using Gaussian elimination / LU with partial pivoting. */
    public static double[] solveLu(double[][] a, double[] b) {
        validateSquare(a);
        int n = a.length;
        if (b == null || b.length != n) throw new IllegalArgumentException("Dimension mismatch");

        double[][] m = new double[n][n];
        for (int i = 0; i < n; i++) m[i] = a[i].clone();
        double[] rhs = b.clone();

        for (int k = 0; k < n; k++) {
            int pivot = k;
            double maxAbs = Math.abs(m[k][k]);
            for (int i = k + 1; i < n; i++) {
                double abs = Math.abs(m[i][k]);
                if (abs > maxAbs) {
                    maxAbs = abs;
                    pivot = i;
                }
            }
            if (maxAbs < 1e-14) {
                throw new IllegalArgumentException("Matrix is singular or nearly singular");
            }
            if (pivot != k) {
                double[] tmpRow = m[k]; m[k] = m[pivot]; m[pivot] = tmpRow;
                double tmpB = rhs[k]; rhs[k] = rhs[pivot]; rhs[pivot] = tmpB;
            }
            for (int i = k + 1; i < n; i++) {
                double factor = m[i][k] / m[k][k];
                m[i][k] = factor;
                for (int j = k + 1; j < n; j++) {
                    m[i][j] -= factor * m[k][j];
                }
                rhs[i] -= factor * rhs[k];
            }
        }

        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = rhs[i];
            for (int j = i + 1; j < n; j++) sum -= m[i][j] * x[j];
            x[i] = sum / m[i][i];
        }
        return x;
    }

    /** Computes lower-triangular Cholesky factor L such that A = L * L^T for symmetric positive-definite A. */
    public static double[][] cholesky(double[][] a) {
        validateSquare(a);
        int n = a.length;
        double[][] l = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j <= i; j++) {
                double sum = a[i][j];
                for (int k = 0; k < j; k++) {
                    sum -= l[i][k] * l[j][k];
                }
                if (i == j) {
                    if (sum <= 0.0) {
                        throw new IllegalArgumentException("Matrix is not symmetric positive-definite");
                    }
                    l[i][j] = Math.sqrt(sum);
                } else {
                    l[i][j] = sum / l[j][j];
                }
            }
        }
        return l;
    }

    private static void validateSquare(double[][] a) {
        if (a == null || a.length == 0) throw new IllegalArgumentException("Matrix must be non-empty");
        int n = a.length;
        for (double[] row : a) {
            if (row == null || row.length != n) throw new IllegalArgumentException("Matrix must be square");
        }
    }
}
