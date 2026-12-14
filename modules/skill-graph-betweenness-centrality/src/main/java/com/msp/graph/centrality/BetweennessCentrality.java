package com.msp.graph.centrality;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Brandes' O(VE) exact betweenness centrality algorithm for unweighted directed or undirected graphs (Pure Java 21).
 */
public final class BetweennessCentrality {

    private BetweennessCentrality() {
    }

    public static <T> Map<T, Double> compute(Map<T, ? extends Collection<T>> adjacency, boolean undirected, boolean normalized) {
        Objects.requireNonNull(adjacency, "adjacency");
        Set<T> nodeSet = new LinkedHashSet<>(adjacency.keySet());
        for (Collection<T> targets : adjacency.values()) {
            if (targets != null) nodeSet.addAll(targets);
        }
        List<T> nodes = new ArrayList<>(nodeSet);
        int n = nodes.size();
        Map<T, Double> cb = new LinkedHashMap<>();
        for (T v : nodes) cb.put(v, 0.0);
        if (n == 0) return cb;

        Map<T, Set<T>> adj = new LinkedHashMap<>();
        for (T v : nodes) adj.put(v, new LinkedHashSet<>());
        for (Map.Entry<T, ? extends Collection<T>> e : adjacency.entrySet()) {
            if (e.getValue() == null) continue;
            for (T w : e.getValue()) {
                adj.get(e.getKey()).add(w);
                if (undirected) adj.get(w).add(e.getKey());
            }
        }

        for (T s : nodes) {
            Deque<T> stack = new ArrayDeque<>();
            Map<T, List<T>> pred = new LinkedHashMap<>();
            Map<T, Double> sigma = new LinkedHashMap<>();
            Map<T, Integer> dist = new LinkedHashMap<>();
            for (T v : nodes) {
                pred.put(v, new ArrayList<>());
                sigma.put(v, 0.0);
                dist.put(v, -1);
            }
            sigma.put(s, 1.0);
            dist.put(s, 0);
            Deque<T> queue = new ArrayDeque<>();
            queue.add(s);

            while (!queue.isEmpty()) {
                T v = queue.poll();
                stack.push(v);
                int dv = dist.get(v);
                for (T w : adj.get(v)) {
                    if (dist.get(w) < 0) {
                        queue.add(w);
                        dist.put(w, dv + 1);
                    }
                    if (dist.get(w) == dv + 1) {
                        sigma.put(w, sigma.get(w) + sigma.get(v));
                        pred.get(w).add(v);
                    }
                }
            }

            Map<T, Double> delta = new LinkedHashMap<>();
            for (T v : nodes) delta.put(v, 0.0);
            while (!stack.isEmpty()) {
                T w = stack.pop();
                double coeff = (1.0 + delta.get(w)) / sigma.get(w);
                for (T v : pred.get(w)) {
                    delta.put(v, delta.get(v) + sigma.get(v) * coeff);
                }
                if (!w.equals(s)) {
                    cb.put(w, cb.get(w) + delta.get(w));
                }
            }
        }

        double scale = 1.0;
        if (undirected) scale *= 0.5;
        if (normalized && n > 2) {
            scale /= undirected ? ((n - 1) * (n - 2) / 2.0) : ((n - 1) * (n - 2));
        }
        for (T v : nodes) cb.put(v, cb.get(v) * scale);
        return cb;
    }
}
