package com.msp.graph.tsp2opt;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Solves symmetric Traveling Salesman Problem (TSP) instances via Nearest-Neighbor tour
 * construction followed by iterative 2-Opt edge-reversal local search.
 */
public final class TspTwoOptSolver {

    public record TourResult(List<Integer> route, double totalDistance) {
        public TourResult { route = List.copyOf(route); }
    }

    private TspTwoOptSolver() {}

    public static TourResult solve(double[][] distMatrix) {
        Objects.requireNonNull(distMatrix, "distMatrix");
        int n = distMatrix.length;
        if (n == 0) return new TourResult(List.of(), 0.0);
        for (double[] row : distMatrix) {
            if (row == null || row.length != n) throw new IllegalArgumentException("Distance matrix must be square");
        }
        if (n == 1) return new TourResult(List.of(0), 0.0);

        // Nearest-neighbor initial tour
        int[] tour = new int[n];
        boolean[] visited = new boolean[n];
        tour[0] = 0;
        visited[0] = true;
        for (int i = 1; i < n; i++) {
            int last = tour[i - 1];
            int best = -1;
            double bestDist = Double.POSITIVE_INFINITY;
            for (int c = 0; c < n; c++) {
                if (!visited[c] && distMatrix[last][c] < bestDist) {
                    bestDist = distMatrix[last][c];
                    best = c;
                }
            }
            tour[i] = best;
            visited[best] = true;
        }

        // 2-opt improvement
        boolean improved = true;
        while (improved) {
            improved = false;
            for (int i = 1; i < n - 1; i++) {
                for (int k = i + 1; k < n; k++) {
                    int a = tour[i - 1], b = tour[i];
                    int c = tour[k], d = tour[(k + 1) % n];
                    double before = distMatrix[a][b] + distMatrix[c][d];
                    double after = distMatrix[a][c] + distMatrix[b][d];
                    if (after + 1e-9 < before) {
                        reverse(tour, i, k);
                        improved = true;
                    }
                }
            }
        }

        List<Integer> route = new ArrayList<>(n);
        double total = 0.0;
        for (int i = 0; i < n; i++) {
            route.add(tour[i]);
            total += distMatrix[tour[i]][tour[(i + 1) % n]];
        }
        return new TourResult(route, total);
    }

    private static void reverse(int[] arr, int i, int k) {
        while (i < k) {
            int tmp = arr[i];
            arr[i] = arr[k];
            arr[k] = tmp;
            i++;
            k--;
        }
    }
}
