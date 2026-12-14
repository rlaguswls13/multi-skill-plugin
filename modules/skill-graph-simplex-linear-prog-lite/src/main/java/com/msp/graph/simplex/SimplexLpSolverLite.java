package com.msp.graph.simplex;

import java.util.Objects;

/**
 * Standard-form Linear Programming Simplex solver maximizing {@code c^T x}
 * subject to {@code A x <= b}, {@code x >= 0} (with {@code b >= 0}).
 */
public final class SimplexLpSolverLite {

    public record LpSolution(double optimalValue, double[] variables, int iterations) {
        public LpSolution { variables = variables.clone(); }
    }

    private static final double EPS = 1e-9;

    private SimplexLpSolverLite() {}

    public static LpSolution maximize(double[] c, double[][] a, double[] b) {
        Objects.requireNonNull(c, "c");
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        int m = b.length;
        int n = c.length;
        if (a.length != m) throw new IllegalArgumentException("Row count of A must equal length of b");
        for (int i = 0; i < m; i++) {
            if (b[i] < 0) throw new IllegalArgumentException("Standard form requires b[i] >= 0");
            if (a[i].length != n) throw new IllegalArgumentException("Column count of A must equal length of c");
        }

        double[][] t = new double[m + 1][n + m + 1];
        for (int i = 0; i < m; i++) {
            System.arraycopy(a[i], 0, t[i], 0, n);
            t[i][n + i] = 1.0;
            t[i][n + m] = b[i];
        }
        for (int j = 0; j < n; j++) t[m][j] = c[j];

        int[] basis = new int[m];
        for (int i = 0; i < m; i++) basis[i] = n + i;

        int iterations = 0;
        while (iterations < 10_000) {
            int enterCol = -1;
            for (int j = 0; j < n + m; j++) {
                if (t[m][j] > EPS) { enterCol = j; break; } // Bland's rule prevents cycling
            }
            if (enterCol == -1) break;

            int leaveRow = -1;
            double minRatio = Double.POSITIVE_INFINITY;
            for (int i = 0; i < m; i++) {
                if (t[i][enterCol] > EPS) {
                    double ratio = t[i][n + m] / t[i][enterCol];
                    if (ratio < minRatio - EPS) {
                        minRatio = ratio;
                        leaveRow = i;
                    }
                }
            }
            if (leaveRow == -1) throw new IllegalStateException("Linear program is unbounded");

            pivot(t, leaveRow, enterCol);
            basis[leaveRow] = enterCol;
            iterations++;
        }

        double[] x = new double[n];
        for (int i = 0; i < m; i++) {
            if (basis[i] < n) x[basis[i]] = t[i][n + m];
        }
        return new LpSolution(-t[m][n + m], x, iterations);
    }

    private static void pivot(double[][] t, int p, int q) {
        int rows = t.length;
        int cols = t[0].length;
        double pivotVal = t[p][q];
        for (int j = 0; j < cols; j++) t[p][j] /= pivotVal;
        for (int i = 0; i < rows; i++) {
            if (i == p) continue;
            double factor = t[i][q];
            if (Math.abs(factor) > EPS) {
                for (int j = 0; j < cols; j++) t[i][j] -= factor * t[p][j];
            }
        }
    }
}
