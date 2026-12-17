package com.msp.sql.nestedset;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java Nested Set Model (MPTT) calculator.
 * Converts an adjacency-list tree into {@code (id, lft, rgt, depth)} tuples
 * and supports subtree queries and structural integrity validation.
 */
public final class NestedSetCalculator {

    public record TreeNode(String id, List<TreeNode> children) {
        public TreeNode {
            Objects.requireNonNull(id, "id");
            children = children == null ? List.of() : List.copyOf(children);
        }

        public static TreeNode leaf(String id) {
            return new TreeNode(id, List.of());
        }
    }

    public record NestedSetEntry(String id, int lft, int rgt, int depth) {
        public int descendantCount() {
            return (rgt - lft - 1) / 2;
        }

        public boolean isLeaf() {
            return rgt == lft + 1;
        }
    }

    private NestedSetCalculator() {
    }

    public static Map<String, NestedSetEntry> compute(TreeNode root) {
        Objects.requireNonNull(root, "root");
        Map<String, NestedSetEntry> result = new LinkedHashMap<>();
        int[] counter = {1};
        dfs(root, 0, counter, result);
        return Collections.unmodifiableMap(result);
    }

    public static List<NestedSetEntry> subtreeOf(Map<String, NestedSetEntry> entries, String nodeId) {
        NestedSetEntry target = entries.get(nodeId);
        if (target == null) throw new IllegalArgumentException("Unknown node: " + nodeId);
        List<NestedSetEntry> out = new ArrayList<>();
        for (NestedSetEntry e : entries.values()) {
            if (e.lft() > target.lft() && e.rgt() < target.rgt()) {
                out.add(e);
            }
        }
        return List.copyOf(out);
    }

    public static boolean isValid(List<NestedSetEntry> entries) {
        if (entries == null || entries.isEmpty()) return false;
        int n = entries.size();
        boolean[] seen = new boolean[2 * n + 1];
        for (NestedSetEntry e : entries) {
            if (e.lft() < 1 || e.rgt() > 2 * n || e.lft() >= e.rgt()) return false;
            if (seen[e.lft()] || seen[e.rgt()]) return false;
            seen[e.lft()] = true;
            seen[e.rgt()] = true;
        }
        for (int i = 1; i <= 2 * n; i++) {
            if (!seen[i]) return false;
        }
        return true;
    }

    private static void dfs(TreeNode node, int depth, int[] counter, Map<String, NestedSetEntry> out) {
        if (out.containsKey(node.id())) {
            throw new IllegalArgumentException("Duplicate node id: " + node.id());
        }
        int lft = counter[0]++;
        out.put(node.id(), null);
        for (TreeNode child : node.children()) {
            dfs(child, depth + 1, counter, out);
        }
        int rgt = counter[0]++;
        out.put(node.id(), new NestedSetEntry(node.id(), lft, rgt, depth));
    }
}
