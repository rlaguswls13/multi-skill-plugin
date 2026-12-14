package com.msp.graph.lca;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * O(N log N) preprocessing, O(log N) Lowest Common Ancestor (LCA) &amp; tree distance solver via Binary Lifting (Pure Java 21).
 */
public final class BinaryLiftingLca {

    private final int n;
    private final int maxLog;
    private final int[] depth;
    private final int[][] up;

    public BinaryLiftingLca(int nodeCount, int root, List<int[]> undirectedEdges) {
        if (nodeCount < 1) throw new IllegalArgumentException("nodeCount must be >= 1");
        if (root < 0 || root >= nodeCount) throw new IllegalArgumentException("root out of range");
        this.n = nodeCount;
        this.maxLog = Math.max(1, 32 - Integer.numberOfLeadingZeros(nodeCount));
        this.depth = new int[nodeCount];
        this.up = new int[maxLog][nodeCount];
        for (int[] row : up) Arrays.fill(row, -1);

        List<List<Integer>> adj = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) adj.add(new ArrayList<>());
        for (int[] e : undirectedEdges) {
            adj.get(e[0]).add(e[1]);
            adj.get(e[1]).add(e[0]);
        }

        boolean[] visited = new boolean[nodeCount];
        Deque<Integer> q = new ArrayDeque<>();
        visited[root] = true;
        depth[root] = 0;
        up[0][root] = root;
        q.add(root);

        while (!q.isEmpty()) {
            int u = q.poll();
            for (int v : adj.get(u)) {
                if (!visited[v]) {
                    visited[v] = true;
                    depth[v] = depth[u] + 1;
                    up[0][v] = u;
                    q.add(v);
                }
            }
        }

        for (int k = 1; k < maxLog; k++) {
            for (int v = 0; v < nodeCount; v++) {
                int mid = up[k - 1][v];
                up[k][v] = mid < 0 ? -1 : up[k - 1][mid];
            }
        }
    }

    public int lca(int u, int v) {
        validateNode(u);
        validateNode(v);
        if (depth[u] < depth[v]) {
            int tmp = u; u = v; v = tmp;
        }
        int diff = depth[u] - depth[v];
        for (int k = 0; k < maxLog; k++) {
            if (((diff >> k) & 1) != 0) u = up[k][u];
        }
        if (u == v) return u;
        for (int k = maxLog - 1; k >= 0; k--) {
            if (up[k][u] != up[k][v]) {
                u = up[k][u];
                v = up[k][v];
            }
        }
        return up[0][u];
    }

    public int distance(int u, int v) {
        int ancestor = lca(u, v);
        return depth[u] + depth[v] - 2 * depth[ancestor];
    }

    public int depthOf(int u) {
        validateNode(u);
        return depth[u];
    }

    private void validateNode(int u) {
        if (u < 0 || u >= n) throw new IllegalArgumentException("Node out of range: " + u);
    }
}
