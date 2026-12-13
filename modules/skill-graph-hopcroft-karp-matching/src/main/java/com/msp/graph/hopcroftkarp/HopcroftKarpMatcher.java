package com.msp.graph.hopcroftkarp;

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
 * Hopcroft-Karp {@code O(E * sqrt(V))} maximum cardinality bipartite matching engine
 * with Konig's theorem minimum vertex cover extraction.
 */
public final class HopcroftKarpMatcher {

    private static final int INF = Integer.MAX_VALUE / 2;

    private HopcroftKarpMatcher() {
    }

    /**
     * Computes a maximum cardinality matching and its corresponding Konig minimum vertex cover.
     */
    public static <L, R> BipartiteMatchingResult<L, R> findMaximumMatching(BipartiteGraph<L, R> graph) {
        if (graph == null) {
            throw new IllegalArgumentException("graph must not be null");
        }

        List<L> leftList = new ArrayList<>(graph.leftNodes());
        List<R> rightList = new ArrayList<>(graph.rightNodes());
        int nL = leftList.size();
        int nR = rightList.size();

        if (nL == 0 || nR == 0) {
            return new BipartiteMatchingResult<>(
                    0,
                    Map.of(),
                    Map.of(),
                    new MinimumVertexCover<>(Set.of(), Set.of())
            );
        }

        Map<R, Integer> rightIndex = new LinkedHashMap<>(nR * 2);
        for (int i = 0; i < nR; i++) {
            rightIndex.put(rightList.get(i), i);
        }

        int[][] adj = new int[nL][];
        for (int u = 0; u < nL; u++) {
            Set<R> neighbors = graph.neighborsOf(leftList.get(u));
            int[] arr = new int[neighbors.size()];
            int k = 0;
            for (R r : neighbors) {
                arr[k++] = rightIndex.get(r);
            }
            adj[u] = arr;
        }

        // 1-indexed matching arrays: 0 is NIL sentinel
        int[] pairU = new int[nL + 1];
        int[] pairV = new int[nR + 1];
        int[] dist = new int[nL + 1];

        int matching = 0;
        while (bfs(adj, pairU, pairV, dist, nL)) {
            for (int u = 1; u <= nL; u++) {
                if (pairU[u] == 0 && dfs(adj, pairU, pairV, dist, u)) {
                    matching++;
                }
            }
        }

        Map<L, R> leftToRight = new LinkedHashMap<>();
        Map<R, L> rightToLeft = new LinkedHashMap<>();
        for (int u = 1; u <= nL; u++) {
            if (pairU[u] != 0) {
                L left = leftList.get(u - 1);
                R right = rightList.get(pairU[u] - 1);
                leftToRight.put(left, right);
                rightToLeft.put(right, left);
            }
        }

        MinimumVertexCover<L, R> cover = computeKonigCover(leftList, rightList, adj, pairU, pairV);
        return new BipartiteMatchingResult<>(matching, leftToRight, rightToLeft, cover);
    }

    /**
     * Derives a minimum vertex cover via Konig's theorem from a maximum matching map.
     */
    public static <L, R> MinimumVertexCover<L, R> minimumVertexCover(
            BipartiteGraph<L, R> graph,
            Map<L, R> maximumMatching
    ) {
        if (graph == null) {
            throw new IllegalArgumentException("graph must not be null");
        }
        if (maximumMatching == null) {
            throw new IllegalArgumentException("maximumMatching must not be null");
        }

        List<L> leftList = new ArrayList<>(graph.leftNodes());
        List<R> rightList = new ArrayList<>(graph.rightNodes());
        int nL = leftList.size();
        int nR = rightList.size();

        Map<R, Integer> rightIndex = new LinkedHashMap<>(nR * 2);
        for (int i = 0; i < nR; i++) {
            rightIndex.put(rightList.get(i), i);
        }

        int[][] adj = new int[nL][];
        int[] pairU = new int[nL + 1];
        int[] pairV = new int[nR + 1];

        for (int u = 0; u < nL; u++) {
            L left = leftList.get(u);
            Set<R> neighbors = graph.neighborsOf(left);
            int[] arr = new int[neighbors.size()];
            int k = 0;
            for (R r : neighbors) {
                arr[k++] = rightIndex.get(r);
            }
            adj[u] = arr;

            R matched = maximumMatching.get(left);
            if (matched != null) {
                Integer vIdx = rightIndex.get(matched);
                if (vIdx == null || !neighbors.contains(matched)) {
                    throw new IllegalArgumentException("Invalid matched edge: " + left + " -> " + matched);
                }
                if (pairV[vIdx + 1] != 0) {
                    throw new IllegalArgumentException("Right vertex matched more than once: " + matched);
                }
                pairU[u + 1] = vIdx + 1;
                pairV[vIdx + 1] = u + 1;
            }
        }

        return computeKonigCover(leftList, rightList, adj, pairU, pairV);
    }

    private static boolean bfs(int[][] adj, int[] pairU, int[] pairV, int[] dist, int nL) {
        Queue<Integer> queue = new ArrayDeque<>();
        for (int u = 1; u <= nL; u++) {
            if (pairU[u] == 0) {
                dist[u] = 0;
                queue.add(u);
            } else {
                dist[u] = INF;
            }
        }
        dist[0] = INF;

        while (!queue.isEmpty()) {
            int u = queue.poll();
            if (dist[u] < dist[0]) {
                for (int v0 : adj[u - 1]) {
                    int v = v0 + 1;
                    int nextU = pairV[v];
                    if (dist[nextU] == INF) {
                        dist[nextU] = dist[u] + 1;
                        queue.add(nextU);
                    }
                }
            }
        }
        return dist[0] != INF;
    }

    private static boolean dfs(int[][] adj, int[] pairU, int[] pairV, int[] dist, int u) {
        if (u == 0) {
            return true;
        }
        for (int v0 : adj[u - 1]) {
            int v = v0 + 1;
            int nextU = pairV[v];
            if (dist[nextU] == dist[u] + 1 && dfs(adj, pairU, pairV, dist, nextU)) {
                pairV[v] = u;
                pairU[u] = v;
                return true;
            }
        }
        dist[u] = INF;
        return false;
    }

    private static <L, R> MinimumVertexCover<L, R> computeKonigCover(
            List<L> leftList,
            List<R> rightList,
            int[][] adj,
            int[] pairU,
            int[] pairV
    ) {
        int nL = leftList.size();
        int nR = rightList.size();
        boolean[] visitedL = new boolean[nL + 1];
        boolean[] visitedR = new boolean[nR + 1];
        Queue<Integer> queue = new ArrayDeque<>();

        for (int u = 1; u <= nL; u++) {
            if (pairU[u] == 0) {
                visitedL[u] = true;
                queue.add(u);
            }
        }

        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (int v0 : adj[u - 1]) {
                int v = v0 + 1;
                if (pairU[u] != v && !visitedR[v]) {
                    visitedR[v] = true;
                    int matchedU = pairV[v];
                    if (matchedU != 0 && !visitedL[matchedU]) {
                        visitedL[matchedU] = true;
                        queue.add(matchedU);
                    }
                }
            }
        }

        Set<L> leftCover = new LinkedHashSet<>();
        for (int u = 1; u <= nL; u++) {
            if (!visitedL[u]) {
                leftCover.add(leftList.get(u - 1));
            }
        }

        Set<R> rightCover = new LinkedHashSet<>();
        for (int v = 1; v <= nR; v++) {
            if (visitedR[v]) {
                rightCover.add(rightList.get(v - 1));
            }
        }

        return new MinimumVertexCover<>(leftCover, rightCover);
    }
}
