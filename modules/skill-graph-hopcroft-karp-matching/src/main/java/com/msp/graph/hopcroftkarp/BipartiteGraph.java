package com.msp.graph.hopcroftkarp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Unweighted bipartite graph with distinct left ({@code L}) and right ({@code R}) vertex partitions.
 *
 * <p>Preserves insertion order via {@link LinkedHashMap}/{@link LinkedHashSet} for deterministic matching.
 *
 * @param <L> left partition vertex type
 * @param <R> right partition vertex type
 */
public final class BipartiteGraph<L, R> {

    private final Set<L> leftNodes = new LinkedHashSet<>();
    private final Set<R> rightNodes = new LinkedHashSet<>();
    private final Map<L, Set<R>> adjacency = new LinkedHashMap<>();

    public BipartiteGraph<L, R> addLeftNode(L left) {
        if (left == null) {
            throw new IllegalArgumentException("left node must not be null");
        }
        leftNodes.add(left);
        adjacency.computeIfAbsent(left, k -> new LinkedHashSet<>());
        return this;
    }

    public BipartiteGraph<L, R> addRightNode(R right) {
        if (right == null) {
            throw new IllegalArgumentException("right node must not be null");
        }
        rightNodes.add(right);
        return this;
    }

    public BipartiteGraph<L, R> addEdge(L left, R right) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("edge endpoints must not be null");
        }
        leftNodes.add(left);
        rightNodes.add(right);
        adjacency.computeIfAbsent(left, k -> new LinkedHashSet<>()).add(right);
        return this;
    }

    public Set<L> leftNodes() {
        return Collections.unmodifiableSet(leftNodes);
    }

    public Set<R> rightNodes() {
        return Collections.unmodifiableSet(rightNodes);
    }

    public Set<R> neighborsOf(L left) {
        Set<R> neighbors = adjacency.get(left);
        return neighbors == null ? Set.of() : Collections.unmodifiableSet(neighbors);
    }
}
