package com.msp.graph.floydwarshall;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable all-pairs shortest-path result produced by {@link FloydWarshallSolver}.
 *
 * @param <T> node identifier type
 */
public final class FloydWarshallResult<T> {

    private final List<T> nodes;
    private final Map<T, Integer> indexByNode;
    private final double[][] dist;
    private final int[][] next;
    private final Set<T> negativeCycleNodes;

    FloydWarshallResult(List<T> nodes, double[][] dist, int[][] next) {
        this.nodes = List.copyOf(nodes);
        Map<T, Integer> idx = new HashMap<>(this.nodes.size() * 2);
        for (int i = 0; i < this.nodes.size(); i++) {
            idx.put(this.nodes.get(i), i);
        }
        this.indexByNode = Collections.unmodifiableMap(idx);
        this.dist = deepCopy(dist);
        this.next = deepCopy(next);

        Set<T> negNodes = new LinkedHashSet<>();
        for (int i = 0; i < this.nodes.size(); i++) {
            if (this.dist[i][i] < 0.0) {
                negNodes.add(this.nodes.get(i));
            }
        }
        this.negativeCycleNodes = Collections.unmodifiableSet(negNodes);
    }

    /**
     * Returns the ordered list of nodes corresponding to row/column indices of {@link #distanceMatrix()}.
     */
    public List<T> nodes() {
        return nodes;
    }

    /**
     * Returns a defensive deep copy of the {@code N x N} all-pairs distance matrix.
     * Unreachable pairs contain {@link Double#POSITIVE_INFINITY}.
     */
    public double[][] distanceMatrix() {
        return deepCopy(dist);
    }

    /**
     * Returns {@code true} if any diagonal entry {@code dist[i][i] < 0.0}, indicating a negative-weight cycle.
     */
    public boolean hasNegativeCycle() {
        return !negativeCycleNodes.isEmpty();
    }

    /**
     * Returns all nodes whose diagonal distance {@code dist[i][i] < 0.0}.
     */
    public Set<T> negativeCycleNodes() {
        return negativeCycleNodes;
    }

    /**
     * Returns the shortest distance from {@code from} to {@code to}, or {@link Optional#empty()}
     * if either node is absent, {@code to} is unreachable from {@code from}, or a negative cycle
     * can be traversed between {@code from} and {@code to}.
     */
    public Optional<Double> distance(T from, T to) {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Target node must not be null");
        Integer i = indexByNode.get(from);
        Integer j = indexByNode.get(to);
        if (i == null || j == null) {
            return Optional.empty();
        }
        if (Double.isInfinite(dist[i][j]) || isAffectedByNegativeCycle(i, j)) {
            return Optional.empty();
        }
        return Optional.of(dist[i][j]);
    }

    /**
     * Reconstructs the shortest path from {@code from} to {@code to}, or returns
     * {@link Optional#empty()} if either node is absent, unreachable, or affected by a negative cycle.
     */
    public Optional<List<T>> shortestPath(T from, T to) {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Target node must not be null");
        Integer i = indexByNode.get(from);
        Integer j = indexByNode.get(to);
        if (i == null || j == null) {
            return Optional.empty();
        }
        if (next[i][j] == -1 || Double.isInfinite(dist[i][j]) || isAffectedByNegativeCycle(i, j)) {
            return Optional.empty();
        }

        List<T> path = new ArrayList<>();
        int curr = i;
        path.add(nodes.get(curr));
        int maxSteps = nodes.size();
        int steps = 0;
        while (curr != j) {
            curr = next[curr][j];
            if (curr == -1 || ++steps > maxSteps) {
                return Optional.empty();
            }
            path.add(nodes.get(curr));
        }
        return Optional.of(List.copyOf(path));
    }

    private boolean isAffectedByNegativeCycle(int i, int j) {
        if (negativeCycleNodes.isEmpty()) {
            return false;
        }
        int n = nodes.size();
        for (int k = 0; k < n; k++) {
            if (dist[k][k] < 0.0 && !Double.isInfinite(dist[i][k]) && !Double.isInfinite(dist[k][j])) {
                return true;
            }
        }
        return false;
    }

    private static double[][] deepCopy(double[][] src) {
        double[][] copy = new double[src.length][];
        for (int i = 0; i < src.length; i++) {
            copy[i] = Arrays.copyOf(src[i], src[i].length);
        }
        return copy;
    }

    private static int[][] deepCopy(int[][] src) {
        int[][] copy = new int[src.length][];
        for (int i = 0; i < src.length; i++) {
            copy[i] = Arrays.copyOf(src[i], src[i].length);
        }
        return copy;
    }
}
