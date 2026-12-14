package com.msp.graph.louvain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lightweight greedy modularity-optimization (Louvain Phase-1) community detector for undirected weighted graphs (Pure Java 21).
 */
public final class LouvainCommunityDetector {

    public record CommunityResult<T>(Map<T, Integer> nodeToCommunity, double modularity, int communityCount) {
    }

    private final Map<String, Map<String, Double>> adj = new LinkedHashMap<>();

    public LouvainCommunityDetector addEdge(String u, String v, double weight) {
        Objects.requireNonNull(u, "u");
        Objects.requireNonNull(v, "v");
        if (weight <= 0) throw new IllegalArgumentException("weight must be > 0");
        adj.computeIfAbsent(u, k -> new LinkedHashMap<>()).merge(v, weight, Double::sum);
        if (!u.equals(v)) {
            adj.computeIfAbsent(v, k -> new LinkedHashMap<>()).merge(u, weight, Double::sum);
        }
        return this;
    }

    public CommunityResult<String> detect(int maxPasses) {
        List<String> nodes = new ArrayList<>(adj.keySet());
        int n = nodes.size();
        if (n == 0) return new CommunityResult<>(Map.of(), 0.0, 0);

        Map<String, Integer> comm = new LinkedHashMap<>();
        Map<String, Double> ki = new LinkedHashMap<>();
        double twoM = 0.0;
        for (int i = 0; i < n; i++) {
            String u = nodes.get(i);
            comm.put(u, i);
            double deg = adj.get(u).values().stream().mapToDouble(Double::doubleValue).sum();
            ki.put(u, deg);
            twoM += deg;
        }
        if (twoM == 0.0) return new CommunityResult<>(Map.copyOf(comm), 0.0, n);

        Map<Integer, Double> sigmaTot = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) sigmaTot.put(i, ki.get(nodes.get(i)));

        for (int pass = 0; pass < maxPasses; pass++) {
            boolean improved = false;
            for (String u : nodes) {
                int currentC = comm.get(u);
                double kU = ki.get(u);

                // Remove u from its current community
                sigmaTot.put(currentC, sigmaTot.get(currentC) - kU);

                Map<Integer, Double> neighborCommWeights = new LinkedHashMap<>();
                neighborCommWeights.put(currentC, 0.0);
                for (Map.Entry<String, Double> e : adj.get(u).entrySet()) {
                    if (!e.getKey().equals(u)) {
                        int nc = comm.get(e.getKey());
                        neighborCommWeights.merge(nc, e.getValue(), Double::sum);
                    }
                }

                int bestC = currentC;
                double bestGain = Double.NEGATIVE_INFINITY;
                for (Map.Entry<Integer, Double> e : neighborCommWeights.entrySet()) {
                    int candidateC = e.getKey();
                    double kIn = e.getValue();
                    double sTot = sigmaTot.getOrDefault(candidateC, 0.0);
                    double gain = (kIn - (sTot * kU) / twoM);
                    if (gain > bestGain + 1e-12) {
                        bestGain = gain;
                        bestC = candidateC;
                    }
                }

                comm.put(u, bestC);
                sigmaTot.put(bestC, sigmaTot.getOrDefault(bestC, 0.0) + kU);
                if (bestC != currentC) improved = true;
            }
            if (!improved) break;
        }

        // Renumber communities compactly 0..k-1
        Map<Integer, Integer> remap = new LinkedHashMap<>();
        Map<String, Integer> normalized = new LinkedHashMap<>();
        for (String u : nodes) {
            int cid = remap.computeIfAbsent(comm.get(u), k -> remap.size());
            normalized.put(u, cid);
        }

        double q = computeModularity(normalized, ki, twoM);
        return new CommunityResult<>(Map.copyOf(normalized), q, remap.size());
    }

    private double computeModularity(Map<String, Integer> comm, Map<String, Double> ki, double twoM) {
        double q = 0.0;
        for (String u : adj.keySet()) {
            int cu = comm.get(u);
            for (String v : adj.keySet()) {
                if (cu == comm.get(v)) {
                    double aij = adj.get(u).getOrDefault(v, 0.0);
                    q += (aij - (ki.get(u) * ki.get(v)) / twoM);
                }
            }
        }
        return q / twoM;
    }
}
