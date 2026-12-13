package com.msp.graph.dinic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Dinic's Maximum Flow &amp; Minimum Cut solver using BFS level graphs and
 * blocking-flow DFS with current-arc optimization.
 *
 * <p>Time complexity: {@code O(V^2 * E)} in general networks, and {@code O(E * sqrt(V))}
 * in unit-capacity networks.
 */
public final class DinicMaxFlowSolver {

    private static final double EPS = 1e-9;

    private DinicMaxFlowSolver() {
    }

    private static final class ResidualEdge {
        final int to;
        final int rev;
        final double capacity;
        double residual;

        ResidualEdge(int to, int rev, double capacity) {
            this.to = to;
            this.rev = rev;
            this.capacity = capacity;
            this.residual = capacity;
        }
    }

    /**
     * Computes maximum flow from {@code source} to {@code sink} along with the
     * corresponding S/T minimum cut partition and cut edges.
     */
    public static <T> MaxFlowMinCutResult<T> solve(FlowNetwork<T> network, T source, T sink) {
        if (network == null) {
            throw new IllegalArgumentException("network must not be null");
        }
        if (source == null || sink == null) {
            throw new IllegalArgumentException("source and sink must not be null");
        }
        if (source.equals(sink)) {
            throw new IllegalArgumentException("source and sink must be distinct: " + source);
        }

        List<T> nodeList = new ArrayList<>(network.nodes());
        Map<T, Integer> indexMap = new LinkedHashMap<>(nodeList.size() * 2);
        for (int i = 0; i < nodeList.size(); i++) {
            indexMap.put(nodeList.get(i), i);
        }

        Integer sourceIdx = indexMap.get(source);
        Integer sinkIdx = indexMap.get(sink);
        if (sourceIdx == null) {
            throw new IllegalArgumentException("source node is not present in network: " + source);
        }
        if (sinkIdx == null) {
            throw new IllegalArgumentException("sink node is not present in network: " + sink);
        }

        int n = nodeList.size();
        @SuppressWarnings("unchecked")
        List<ResidualEdge>[] graph = new List[n];
        for (int i = 0; i < n; i++) {
            graph[i] = new ArrayList<>();
        }

        List<FlowNetwork.EdgeSpec<T>> specs = network.edgeSpecs();
        int[] specFromIdx = new int[specs.size()];
        int[] specToIdx = new int[specs.size()];
        ResidualEdge[] forwardEdges = new ResidualEdge[specs.size()];

        for (int i = 0; i < specs.size(); i++) {
            FlowNetwork.EdgeSpec<T> spec = specs.get(i);
            int u = indexMap.get(spec.from());
            int v = indexMap.get(spec.to());
            specFromIdx[i] = u;
            specToIdx[i] = v;

            ResidualEdge fwd = new ResidualEdge(v, graph[v].size(), spec.capacity());
            ResidualEdge rev = new ResidualEdge(u, graph[u].size(), 0.0);
            graph[u].add(fwd);
            graph[v].add(rev);
            forwardEdges[i] = fwd;
        }

        int[] level = new int[n];
        int[] ptr = new int[n];
        double totalFlow = 0.0;

        while (bfsLevelGraph(graph, level, sourceIdx, sinkIdx)) {
            Arrays.fill(ptr, 0);
            while (true) {
                double pushed = dfsBlockingFlow(graph, level, ptr, sourceIdx, sinkIdx, Double.POSITIVE_INFINITY);
                if (pushed <= EPS) {
                    break;
                }
                totalFlow += pushed;
            }
        }

        // Compute S-side reachable vertices in final residual graph
        boolean[] reachable = new boolean[n];
        Queue<Integer> queue = new ArrayDeque<>();
        reachable[sourceIdx] = true;
        queue.add(sourceIdx);
        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (ResidualEdge edge : graph[u]) {
                if (!reachable[edge.to] && edge.residual > EPS) {
                    reachable[edge.to] = true;
                    queue.add(edge.to);
                }
            }
        }

        Set<T> sourceSide = new LinkedHashSet<>();
        Set<T> sinkSide = new LinkedHashSet<>();
        for (int i = 0; i < n; i++) {
            if (reachable[i]) {
                sourceSide.add(nodeList.get(i));
            } else {
                sinkSide.add(nodeList.get(i));
            }
        }

        List<FlowEdge<T>> edgeFlows = new ArrayList<>(specs.size());
        List<FlowEdge<T>> minCutEdges = new ArrayList<>();
        for (int i = 0; i < specs.size(); i++) {
            FlowNetwork.EdgeSpec<T> spec = specs.get(i);
            double assigned = Math.max(0.0, spec.capacity() - forwardEdges[i].residual);
            if (assigned < 1e-12) {
                assigned = 0.0;
            }
            FlowEdge<T> flowEdge = new FlowEdge<>(spec.from(), spec.to(), spec.capacity(), assigned);
            edgeFlows.add(flowEdge);

            if (spec.capacity() > EPS && reachable[specFromIdx[i]] && !reachable[specToIdx[i]]) {
                minCutEdges.add(flowEdge);
            }
        }

        return new MaxFlowMinCutResult<>(totalFlow, edgeFlows, sourceSide, sinkSide, minCutEdges);
    }

    private static boolean bfsLevelGraph(List<ResidualEdge>[] graph, int[] level, int source, int sink) {
        Arrays.fill(level, -1);
        Queue<Integer> queue = new ArrayDeque<>();
        level[source] = 0;
        queue.add(source);
        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (ResidualEdge edge : graph[u]) {
                if (level[edge.to] == -1 && edge.residual > EPS) {
                    level[edge.to] = level[u] + 1;
                    queue.add(edge.to);
                }
            }
        }
        return level[sink] != -1;
    }

    private static double dfsBlockingFlow(
            List<ResidualEdge>[] graph,
            int[] level,
            int[] ptr,
            int u,
            int sink,
            double pushed
    ) {
        if (pushed <= EPS || u == sink) {
            return pushed;
        }
        List<ResidualEdge> adj = graph[u];
        for (; ptr[u] < adj.size(); ptr[u]++) {
            ResidualEdge edge = adj.get(ptr[u]);
            if (level[edge.to] == level[u] + 1 && edge.residual > EPS) {
                double tr = dfsBlockingFlow(graph, level, ptr, edge.to, sink, Math.min(pushed, edge.residual));
                if (tr > EPS) {
                    edge.residual -= tr;
                    graph[edge.to].get(edge.rev).residual += tr;
                    return tr;
                }
            }
        }
        return 0.0;
    }
}
