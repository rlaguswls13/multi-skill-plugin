package com.msp.graph.spof;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 Single-Point-of-Failure (SPOF) analyzer finding all articulation points
 * (cut vertices) and bridges (cut edges) of an undirected graph in {@code O(V + E)} time
 * using iterative Tarjan DFS low-link values.
 */
public final class BridgeArticulationAnalyzer {

    private BridgeArticulationAnalyzer() {
    }

    /**
     * Analyzes {@code graph} for articulation points, bridges, and connected components.
     *
     * @param graph undirected graph to inspect
     * @param <T>   node identifier type
     * @return immutable {@link SpofAnalysisResult}
     */
    public static <T> SpofAnalysisResult<T> analyze(UndirectedGraph<T> graph) {
        Objects.requireNonNull(graph, "Graph must not be null");

        List<T> nodes = new ArrayList<>(graph.nodes());
        int n = nodes.size();
        if (n == 0) {
            return new SpofAnalysisResult<>(Set.of(), Set.of(), 0);
        }

        Map<T, Integer> indexByNode = new HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            indexByNode.put(nodes.get(i), i);
        }

        List<List<Incidence>> adj = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            adj.add(new ArrayList<>());
        }

        List<UndirectedEdge<T>> edges = graph.edges();
        for (int edgeId = 0; edgeId < edges.size(); edgeId++) {
            UndirectedEdge<T> edge = edges.get(edgeId);
            int u = indexByNode.get(edge.u());
            int v = indexByNode.get(edge.v());
            if (u == v) {
                continue; // self-loop cannot be a bridge or create an articulation point
            }
            adj.get(u).add(new Incidence(v, edgeId));
            adj.get(v).add(new Incidence(u, edgeId));
        }

        int[] disc = new int[n];
        int[] low = new int[n];
        int[] parent = new int[n];
        Arrays.fill(disc, -1);
        Arrays.fill(parent, -1);

        boolean[] isArticulation = new boolean[n];
        Set<UndirectedEdge<T>> bridges = new LinkedHashSet<>();

        int timer = 0;
        int connectedComponents = 0;
        Deque<Frame> stack = new ArrayDeque<>();

        for (int root = 0; root < n; root++) {
            if (disc[root] != -1) {
                continue;
            }
            connectedComponents++;
            disc[root] = low[root] = timer++;
            stack.push(new Frame(root, -1));

            while (!stack.isEmpty()) {
                Frame frame = stack.peek();
                int u = frame.node;
                List<Incidence> neighbors = adj.get(u);

                if (frame.neighborIndex < neighbors.size()) {
                    Incidence inc = neighbors.get(frame.neighborIndex++);
                    if (inc.edgeId == frame.parentEdgeId) {
                        continue;
                    }
                    int v = inc.to;
                    if (disc[v] == -1) {
                        frame.children++;
                        parent[v] = u;
                        disc[v] = low[v] = timer++;
                        stack.push(new Frame(v, inc.edgeId));
                    } else {
                        low[u] = Math.min(low[u], disc[v]);
                    }
                } else {
                    stack.pop();
                    int p = parent[u];
                    if (p != -1) {
                        low[p] = Math.min(low[p], low[u]);
                        if (low[u] > disc[p]) {
                            bridges.add(new UndirectedEdge<>(nodes.get(p), nodes.get(u)));
                        }
                        if (parent[p] != -1 && low[u] >= disc[p]) {
                            isArticulation[p] = true;
                        }
                    } else if (frame.children > 1) {
                        isArticulation[u] = true;
                    }
                }
            }
        }

        Set<T> articulationPoints = new LinkedHashSet<>();
        for (int i = 0; i < n; i++) {
            if (isArticulation[i]) {
                articulationPoints.add(nodes.get(i));
            }
        }

        return new SpofAnalysisResult<>(articulationPoints, bridges, connectedComponents);
    }

    private record Incidence(int to, int edgeId) {
    }

    private static final class Frame {
        final int node;
        final int parentEdgeId;
        int neighborIndex;
        int children;

        Frame(int node, int parentEdgeId) {
            this.node = node;
            this.parentEdgeId = parentEdgeId;
        }
    }
}
