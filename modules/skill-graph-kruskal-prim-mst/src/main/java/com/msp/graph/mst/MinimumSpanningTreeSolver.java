package com.msp.graph.mst;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Pure Java 21 Minimum Spanning Tree (MST) solver providing both:
 * <ul>
 *     <li>{@link #kruskal(MstGraph)} — {@code O(E log E)} using Disjoint Set Union (Union-Find)</li>
 *     <li>{@link #prim(MstGraph)} — {@code O((V + E) log V)} using a binary min-heap {@link PriorityQueue}</li>
 * </ul>
 *
 * <p>When the input graph is disconnected, both algorithms compute the Minimum Spanning Forest
 * across all connected components and set {@link MstResult#isConnected()} to {@code false}.
 */
public final class MinimumSpanningTreeSolver {

    private MinimumSpanningTreeSolver() {
    }

    /**
     * Computes the Minimum Spanning Tree (or Forest) using Kruskal's algorithm with Union-Find.
     *
     * @param graph undirected weighted graph
     * @param <T>   node identifier type
     * @return immutable {@link MstResult}
     */
    public static <T> MstResult<T> kruskal(MstGraph<T> graph) {
        Objects.requireNonNull(graph, "Graph must not be null");

        List<T> nodes = new ArrayList<>(graph.nodes());
        int n = nodes.size();
        if (n <= 1) {
            return new MstResult<>(List.of(), 0.0, true);
        }

        Map<T, Integer> indexByNode = new HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            indexByNode.put(nodes.get(i), i);
        }

        List<MstEdge<T>> sortedEdges = new ArrayList<>(graph.edges());
        sortedEdges.sort(Comparator.comparingDouble(MstEdge::weight));

        UnionFind uf = new UnionFind(n);
        List<MstEdge<T>> selected = new ArrayList<>(n - 1);
        double totalWeight = 0.0;

        for (MstEdge<T> edge : sortedEdges) {
            int u = indexByNode.get(edge.u());
            int v = indexByNode.get(edge.v());
            if (u == v) {
                continue;
            }
            if (uf.union(u, v)) {
                selected.add(edge);
                totalWeight += edge.weight();
                if (selected.size() == n - 1) {
                    break;
                }
            }
        }

        boolean connected = selected.size() == n - 1;
        return new MstResult<>(selected, totalWeight, connected);
    }

    /**
     * Computes the Minimum Spanning Tree (or Forest) using Prim's algorithm with a {@link PriorityQueue}.
     *
     * @param graph undirected weighted graph
     * @param <T>   node identifier type
     * @return immutable {@link MstResult}
     */
    public static <T> MstResult<T> prim(MstGraph<T> graph) {
        Objects.requireNonNull(graph, "Graph must not be null");

        List<T> nodes = new ArrayList<>(graph.nodes());
        int n = nodes.size();
        if (n <= 1) {
            return new MstResult<>(List.of(), 0.0, true);
        }

        Map<T, Integer> indexByNode = new HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            indexByNode.put(nodes.get(i), i);
        }

        List<List<AdjEdge>> adj = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            adj.add(new ArrayList<>());
        }
        for (MstEdge<T> edge : graph.edges()) {
            int u = indexByNode.get(edge.u());
            int v = indexByNode.get(edge.v());
            if (u == v) {
                continue;
            }
            adj.get(u).add(new AdjEdge(u, v, edge.weight()));
            adj.get(v).add(new AdjEdge(v, u, edge.weight()));
        }

        boolean[] inTree = new boolean[n];
        List<MstEdge<T>> selected = new ArrayList<>(n - 1);
        double totalWeight = 0.0;
        PriorityQueue<AdjEdge> pq = new PriorityQueue<>(Comparator.comparingDouble(e -> e.weight));

        for (int start = 0; start < n; start++) {
            if (inTree[start]) {
                continue;
            }
            inTree[start] = true;
            for (AdjEdge e : adj.get(start)) {
                if (!inTree[e.to]) {
                    pq.add(e);
                }
            }

            while (!pq.isEmpty()) {
                AdjEdge best = pq.poll();
                if (inTree[best.to]) {
                    continue;
                }
                inTree[best.to] = true;
                selected.add(new MstEdge<>(nodes.get(best.from), nodes.get(best.to), best.weight));
                totalWeight += best.weight;
                for (AdjEdge next : adj.get(best.to)) {
                    if (!inTree[next.to]) {
                        pq.add(next);
                    }
                }
            }
        }

        boolean connected = selected.size() == n - 1;
        return new MstResult<>(selected, totalWeight, connected);
    }

    private record AdjEdge(int from, int to, double weight) {
    }

    private static final class UnionFind {
        private final int[] parent;
        private final int[] rank;

        UnionFind(int size) {
            this.parent = new int[size];
            this.rank = new int[size];
            for (int i = 0; i < size; i++) {
                parent[i] = i;
            }
        }

        int find(int x) {
            while (parent[x] != x) {
                parent[x] = parent[parent[x]];
                x = parent[x];
            }
            return x;
        }

        boolean union(int a, int b) {
            int rootA = find(a);
            int rootB = find(b);
            if (rootA == rootB) {
                return false;
            }
            if (rank[rootA] < rank[rootB]) {
                parent[rootA] = rootB;
            } else if (rank[rootA] > rank[rootB]) {
                parent[rootB] = rootA;
            } else {
                parent[rootB] = rootA;
                rank[rootA]++;
            }
            return true;
        }
    }
}
