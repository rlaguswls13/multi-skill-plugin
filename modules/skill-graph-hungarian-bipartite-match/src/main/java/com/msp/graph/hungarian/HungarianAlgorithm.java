package com.msp.graph.hungarian;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * O(N^3) Hungarian (Kuhn-Munkres) optimal assignment solver for weighted bipartite graphs.
 *
 * <p>Supports square and rectangular matrices ({@code rows < cols} or {@code rows > cols}),
 * arbitrary finite negative/zero/positive weights, and both minimization and maximization modes.
 */
public final class HungarianAlgorithm {

    private HungarianAlgorithm() {
    }

    /**
     * Finds a minimum-cost assignment for the given cost matrix.
     */
    public static HungarianResult minimize(double[][] costMatrix) {
        return solve(costMatrix, HungarianMode.MINIMIZE);
    }

    /**
     * Finds a maximum-profit assignment for the given profit matrix.
     */
    public static HungarianResult maximize(double[][] profitMatrix) {
        return solve(profitMatrix, HungarianMode.MAXIMIZE);
    }

    /**
     * Solves the linear assignment problem for the given matrix and optimization mode.
     */
    public static HungarianResult solve(double[][] matrix, HungarianMode mode) {
        if (matrix == null || matrix.length == 0) {
            throw new IllegalArgumentException("matrix must not be null or empty");
        }
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }
        int rows = matrix.length;
        if (matrix[0] == null || matrix[0].length == 0) {
            throw new IllegalArgumentException("matrix rows must not be null or empty");
        }
        int cols = matrix[0].length;
        for (int r = 0; r < rows; r++) {
            if (matrix[r] == null || matrix[r].length != cols) {
                throw new IllegalArgumentException("matrix must be rectangular (row " + r + " has mismatched length)");
            }
            for (int c = 0; c < cols; c++) {
                if (!Double.isFinite(matrix[r][c])) {
                    throw new IllegalArgumentException("matrix contains non-finite value at (" + r + "," + c + ")");
                }
            }
        }

        double sign = mode == HungarianMode.MAXIMIZE ? -1.0 : 1.0;
        boolean transposed = rows > cols;

        int n = transposed ? cols : rows;
        int m = transposed ? rows : cols;
        double[][] work = new double[n][m];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double val = sign * matrix[r][c];
                if (transposed) {
                    work[c][r] = val;
                } else {
                    work[r][c] = val;
                }
            }
        }

        // Potential-based Kuhn-Munkres (1-indexed, handles n <= m in O(n^2 * m))
        double[] u = new double[n + 1];
        double[] v = new double[m + 1];
        int[] p = new int[m + 1];
        int[] way = new int[m + 1];

        for (int i = 1; i <= n; i++) {
            p[0] = i;
            int j0 = 0;
            double[] minv = new double[m + 1];
            Arrays.fill(minv, Double.POSITIVE_INFINITY);
            boolean[] used = new boolean[m + 1];

            do {
                used[j0] = true;
                int i0 = p[j0];
                double delta = Double.POSITIVE_INFINITY;
                int j1 = 0;
                for (int j = 1; j <= m; j++) {
                    if (!used[j]) {
                        double cur = work[i0 - 1][j - 1] - u[i0] - v[j];
                        if (cur < minv[j]) {
                            minv[j] = cur;
                            way[j] = j0;
                        }
                        if (minv[j] < delta) {
                            delta = minv[j];
                            j1 = j;
                        }
                    }
                }
                for (int j = 0; j <= m; j++) {
                    if (used[j]) {
                        u[p[j]] += delta;
                        v[j] -= delta;
                    } else {
                        minv[j] -= delta;
                    }
                }
                j0 = j1;
            } while (p[j0] != 0);

            do {
                int j1 = way[j0];
                p[j0] = p[j1];
                j0 = j1;
            } while (j0 != 0);
        }

        int[] rowToCol = new int[rows];
        int[] colToRow = new int[cols];
        Arrays.fill(rowToCol, -1);
        Arrays.fill(colToRow, -1);

        for (int j = 1; j <= m; j++) {
            if (p[j] != 0) {
                int workRow = p[j] - 1;
                int workCol = j - 1;
                int origRow = transposed ? workCol : workRow;
                int origCol = transposed ? workRow : workCol;
                rowToCol[origRow] = origCol;
                colToRow[origCol] = origRow;
            }
        }

        double total = 0.0;
        List<AssignmentPair> assignments = new ArrayList<>(n);
        for (int r = 0; r < rows; r++) {
            int c = rowToCol[r];
            if (c != -1) {
                double val = matrix[r][c];
                total += val;
                assignments.add(new AssignmentPair(r, c, val));
            }
        }

        return new HungarianResult(rowToCol, colToRow, total, mode, assignments);
    }
}
