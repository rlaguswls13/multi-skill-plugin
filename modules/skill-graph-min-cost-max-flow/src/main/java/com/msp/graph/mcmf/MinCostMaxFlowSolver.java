package com.msp.graph.mcmf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;

/**
 * Minimum-Cost Maximum-Flow (MCMF) solver using Successive Shortest Augmenting Paths
 * with Johnson potentials + Dijkstra (and SPFA initialization when negative unit costs exist).
 *
 * <p>Supports an optional target flow limit so callers can either push maximum possible flow
 * or send an exact target volume at minimum total cost.
 */
public final class MinCostMaxFlowSolver {

    private static final long INF = Long.MAX_VALUE / 4;

    private MinCostMaxFlowSolver() {
    }

    private static final class ResidualEdge {
        final int to;
        final int rev;
        final long capacity;
        final long cost;
        long residual;

        ResidualEdge(int to, int rev, long capacity, long cost) {
            this.to = to;
            this.rev = rev;
            this.capacity = capacity;
            this.cost = cost;
            this.residual = capacity;
        }
    }

    /**
     * Computes the minimum-cost maximum flow from {@code source} to {@code sink} with no flow cap.
     */
    public static <T> McmfResult<T> solve(McmfNetwork<T> network, T source, T sink) {
        return solve(network, source, sink, Long.MAX_VALUE);
    }

    /**
     * Computes the minimum-cost flow from {@code source} to {@code sink} up to {@code maxFlowLimit}.
     *
     * @throws IllegalArgumentException if arguments are invalid
     * @throws IllegalStateException    if a negative-cost cycle is reachable from {@code source}
     */
    public static <T> McmfResult<T> solve(McmfNetwork<T> network, T source, T sink, long maxFlowLimit) {
        if (network == null) {
            throw new IllegalArgumentException("network must not be null");
        }
        if (source == null || sink == null) {
            throw new IllegalArgumentException("source and sink must not be null");
        }
        if (source.equals(sink)) {
            throw new IllegalArgumentException("source and sink must be distinct: " + source);
        }
        if (maxFlowLimit < 0L) {
            throw new IllegalArgumentException("maxFlowLimit must be >= 0: " + maxFlowLimit);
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

        List<McmfNetwork.EdgeSpec<T>> specs = network.edgeSpecs();
        if (maxFlowLimit == 0L) {
            List<McmfEdge<T>> zeroAllocations = new ArrayList<>(specs.size());
            for (McmfNetwork.EdgeSpec<T> spec : specs) {
                zeroAllocations.add(new McmfEdge<>(spec.from(), spec.to(), spec.capacity(), spec.unitCost(), 0L));
            }
            return new McmfResult<>(0L, 0L, zeroAllocations, true);
        }

        int n = nodeList.size();
        @SuppressWarnings("unchecked")
        List<ResidualEdge>[] graph = new List[n];
        for (int i = 0; i < n; i++) {
            graph[i] = new ArrayList<>();
        }

        ResidualEdge[] forwardEdges = new ResidualEdge[specs.size()];
        boolean hasNegativeCost = false;
        for (int i = 0; i < specs.size(); i++) {
            McmfNetwork.EdgeSpec<T> spec = specs.get(i);
            int u = indexMap.get(spec.from());
            int v = indexMap.get(spec.to());
            if (spec.capacity() > 0L && spec.unitCost() < 0L) {
                hasNegativeCost = true;
            }
            ResidualEdge fwd = new ResidualEdge(v, graph[v].size(), spec.capacity(), spec.unitCost());
            ResidualEdge rev = new ResidualEdge(u, graph[u].size(), 0L, -spec.unitCost());
            graph[u].add(fwd);
            graph[v].add(rev);
            forwardEdges[i] = fwd;
        }

        long[] potential = new long[n];
        if (hasNegativeCost) {
            initPotentialsSpfa(graph, sourceIdx, potential);
        }

        long[] dist = new long[n];
        int[] prevNode = new int[n];
        int[] prevEdge = new int[n];

        long totalFlow = 0L;
        long totalCost = 0L;

        while (totalFlow < maxFlowLimit) {
            Arrays.fill(dist, INF);
            Arrays.fill(prevNode, -1);
            Arrays.fill(prevEdge, -1);
            dist[sourceIdx] = 0L;

            PriorityQueue<long[]> pq = new PriorityQueue<>(Comparator.comparingLong(a -> a[0]));
            pq.add(new long[]{0L, sourceIdx});

            while (!pq.isEmpty()) {
                long[] cur = pq.poll();
                long d = cur[0];
                int u = (int) cur[1];
                if (d != dist[u]) {
                    continue;
                }
                List<ResidualEdge> adj = graph[u];
                for (int i = 0; i < adj.size(); i++) {
                    ResidualEdge edge = adj.get(i);
                    if (edge.residual <= 0L) {
                        continue;
                    }
                    long reducedCost = edge.cost + potential[u] - potential[edge.to];
                    long nextDist = d + reducedCost;
                    if (nextDist < dist[edge.to]) {
                        dist[edge.to] = nextDist;
                        prevNode[edge.to] = u;
                        prevEdge[edge.to] = i;
                        pq.add(new long[]{nextDist, edge.to});
                    }
                }
            }

            if (dist[sinkIdx] == INF) {
                break;
            }

            for (int v = 0; v < n; v++) {
                if (dist[v] < INF) {
                    potential[v] += dist[v];
                }
            }

            long push = maxFlowLimit - totalFlow;
            for (int v = sinkIdx; v != sourceIdx; v = prevNode[v]) {
                ResidualEdge edge = graph[prevNode[v]].get(prevEdge[v]);
                push = Math.min(push, edge.residual);
            }

            long pathUnitCost = 0L;
            for (int v = sinkIdx; v != sourceIdx; v = prevNode[v]) {
                int u = prevNode[v];
                ResidualEdge edge = graph[u].get(prevEdge[v]);
                edge.residual -= push;
                graph[v].get(edge.rev).residual += push;
                pathUnitCost += edge.cost;
            }

            totalFlow += push;
            totalCost += Math.multiplyExact(push, pathUnitCost);
        }

        List<McmfEdge<T>> allocations = new ArrayList<>(specs.size());
        for (int i = 0; i < specs.size(); i++) {
            McmfNetwork.EdgeSpec<T> spec = specs.get(i);
            long assigned = spec.capacity() - forwardEdges[i].residual;
            allocations.add(new McmfEdge<>(spec.from(), spec.to(), spec.capacity(), spec.unitCost(), assigned));
        }

        boolean reached = maxFlowLimit == Long.MAX_VALUE || totalFlow == maxFlowLimit;
        return new McmfResult<>(totalFlow, totalCost, allocations, reached);
    }

    private static void initPotentialsSpfa(List<ResidualEdge>[] graph, int source, long[] potential) {
        int n = graph.length;
        Arrays.fill(potential, INF);
        boolean[] inQueue = new boolean[n];
        int[] relaxCount = new int[n];
        Queue<Integer> queue = new ArrayDeque<>();

        potential[source] = 0L;
        inQueue[source] = true;
        queue.add(source);

        while (!queue.isEmpty()) {
            int u = queue.poll();
            inQueue[u] = false;
            for (ResidualEdge edge : graph[u]) {
                if (edge.residual <= 0L) {
                    continue;
                }
                long candidate = potential[u] + edge.cost;
                if (candidate < potential[edge.to]) {
                    potential[edge.to] = candidate;
                    if (!inQueue[edge.to]) {
                        relaxCount[edge.to]++;
                        if (relaxCount[edge.to] >= n) {
                            throw new IllegalStateException("Negative-cost cycle detected in MCMF network");
                        }
                        inQueue[edge.to] = true;
                        queue.add(edge.to);
                    }
                }
            }
        }
    }
}
