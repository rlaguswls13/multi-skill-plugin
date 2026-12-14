package com.msp.graph.pagerank;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Power-iteration PageRank solver with dangling-node redistribution and L1 convergence check (Pure Java 21).
 */
public final class PageRankSolver {

    public record RankEntry<T>(T node, double score) {
    }

    private PageRankSolver() {
    }

    public static <T> Map<T, Double> compute(Map<T, ? extends Collection<T>> adjacency,
                                             double damping, int maxIterations, double tolerance) {
        Objects.requireNonNull(adjacency, "adjacency");
        if (damping <= 0.0 || damping >= 1.0) throw new IllegalArgumentException("damping must be in (0, 1)");
        if (maxIterations < 1) throw new IllegalArgumentException("maxIterations must be >= 1");

        Set<T> nodesSet = new LinkedHashSet<>(adjacency.keySet());
        for (Collection<T> targets : adjacency.values()) {
            if (targets != null) nodesSet.addAll(targets);
        }
        List<T> nodes = new ArrayList<>(nodesSet);
        int n = nodes.size();
        if (n == 0) return Map.of();

        Map<T, Integer> idx = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) idx.put(nodes.get(i), i);

        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) {
            Collection<T> targets = adjacency.get(nodes.get(i));
            if (targets == null || targets.isEmpty()) {
                out[i] = new int[0];
            } else {
                Set<Integer> uniq = new LinkedHashSet<>();
                for (T t : targets) uniq.add(idx.get(t));
                out[i] = uniq.stream().mapToInt(Integer::intValue).toArray();
            }
        }

        double[] rank = new double[n];
        double init = 1.0 / n;
        for (int i = 0; i < n; i++) rank[i] = init;

        double[] next = new double[n];
        double teleport = (1.0 - damping) / n;

        for (int iter = 0; iter < maxIterations; iter++) {
            double danglingSum = 0.0;
            for (int i = 0; i < n; i++) {
                next[i] = teleport;
                if (out[i].length == 0) danglingSum += rank[i];
            }
            double danglingShare = damping * danglingSum / n;
            for (int i = 0; i < n; i++) next[i] += danglingShare;

            for (int i = 0; i < n; i++) {
                if (out[i].length > 0) {
                    double share = damping * rank[i] / out[i].length;
                    for (int target : out[i]) next[target] += share;
                }
            }

            double diff = 0.0;
            for (int i = 0; i < n; i++) {
                diff += Math.abs(next[i] - rank[i]);
                rank[i] = next[i];
            }
            if (diff < tolerance) break;
        }

        Map<T, Double> result = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) result.put(nodes.get(i), rank[i]);
        return result;
    }

    public static <T> List<RankEntry<T>> topK(Map<T, Double> scores, int k) {
        return scores.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(k)
                .map(e -> new RankEntry<>(e.getKey(), e.getValue()))
                .toList();
    }
}
