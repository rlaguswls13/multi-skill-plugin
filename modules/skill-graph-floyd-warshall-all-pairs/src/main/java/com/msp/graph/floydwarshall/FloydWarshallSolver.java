package com.msp.graph.floydwarshall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 Floyd-Warshall all-pairs shortest-path solver ({@code O(V^3)} time, {@code O(V^2)} space).
 *
 * <p>Supports negative edge weights, parallel edges (retaining minimum weight), full path
 * reconstruction, and negative-cycle detection via diagonal inspection ({@code dist[i][i] < 0}).
 */
public final class FloydWarshallSolver {

    private FloydWarshallSolver() {
    }

    /**
     * Computes all-pairs shortest paths for {@code graph}.
     *
     * @param graph weighted graph
     * @param <T>   node identifier type
     * @return immutable {@link FloydWarshallResult}
     */
    public static <T> FloydWarshallResult<T> solve(FloydWarshallGraph<T> graph) {
        Objects.requireNonNull(graph, "Graph must not be null");

        List<T> nodes = new ArrayList<>(graph.nodes());
        int n = nodes.size();
        Map<T, Integer> indexByNode = new HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            indexByNode.put(nodes.get(i), i);
        }

        double[][] dist = new double[n][n];
        int[][] next = new int[n][n];
        for (int i = 0; i < n; i++) {
            Arrays.fill(dist[i], Double.POSITIVE_INFINITY);
            Arrays.fill(next[i], -1);
            dist[i][i] = 0.0;
            next[i][i] = i;
        }

        for (FloydWarshallGraph.Edge<T> edge : graph.edges()) {
            int u = indexByNode.get(edge.from());
            int v = indexByNode.get(edge.to());
            if (edge.weight() < dist[u][v]) {
                dist[u][v] = edge.weight();
                next[u][v] = v;
            }
        }

        for (int k = 0; k < n; k++) {
            for (int i = 0; i < n; i++) {
                if (Double.isInfinite(dist[i][k])) {
                    continue;
                }
                for (int j = 0; j < n; j++) {
                    if (Double.isInfinite(dist[k][j])) {
                        continue;
                    }
                    double throughK = dist[i][k] + dist[k][j];
                    if (throughK < dist[i][j]) {
                        dist[i][j] = throughK;
                        next[i][j] = next[i][k];
                    }
                }
            }
        }

        return new FloydWarshallResult<>(nodes, dist, next);
    }
}
