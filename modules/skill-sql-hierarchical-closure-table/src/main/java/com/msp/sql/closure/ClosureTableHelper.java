package com.msp.sql.closure;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java Closure Table hierarchy manager and SQL statement generator.
 * Tracks all (ancestor, descendant, depth) tuples for O(1) subtree and ancestor queries.
 */
public final class ClosureTableHelper {

    public record ClosureEdge(String ancestor, String descendant, int depth) {}

    private final Set<ClosureEdge> edges = new LinkedHashSet<>();

    public void addRoot(String nodeId) {
        validateId(nodeId);
        edges.add(new ClosureEdge(nodeId, nodeId, 0));
    }

    public void addChild(String parentId, String childId) {
        validateId(parentId);
        validateId(childId);
        if (parentId.equals(childId)) {
            throw new IllegalArgumentException("Node cannot be its own parent");
        }
        List<ClosureEdge> toAdd = new ArrayList<>();
        boolean parentFound = false;
        for (ClosureEdge e : edges) {
            if (e.descendant().equals(parentId)) {
                parentFound = true;
                toAdd.add(new ClosureEdge(e.ancestor(), childId, e.depth() + 1));
            }
        }
        if (!parentFound) {
            throw new IllegalArgumentException("Parent not found in closure table: " + parentId);
        }
        toAdd.add(new ClosureEdge(childId, childId, 0));
        edges.addAll(toAdd);
    }

    public List<String> descendantsOf(String ancestorId) {
        return edges.stream()
                .filter(e -> e.ancestor().equals(ancestorId) && e.depth() > 0)
                .map(ClosureEdge::descendant)
                .toList();
    }

    public List<String> ancestorsOf(String descendantId) {
        return edges.stream()
                .filter(e -> e.descendant().equals(descendantId) && e.depth() > 0)
                .sorted((a, b) -> Integer.compare(b.depth(), a.depth()))
                .map(ClosureEdge::ancestor)
                .toList();
    }

    public List<ClosureEdge> allEdges() {
        return List.copyOf(edges);
    }

    public static String insertChildSql(String closureTable) {
        if (closureTable == null || !closureTable.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            throw new IllegalArgumentException("Invalid table name");
        }
        return "INSERT INTO " + closureTable + " (ancestor_id, descendant_id, depth) "
                + "SELECT ancestor_id, ?, depth + 1 FROM " + closureTable + " WHERE descendant_id = ? "
                + "UNION ALL SELECT ?, ?, 0";
    }

    private static void validateId(String id) {
        Objects.requireNonNull(id, "nodeId");
        if (id.isBlank()) throw new IllegalArgumentException("nodeId must not be blank");
    }
}
