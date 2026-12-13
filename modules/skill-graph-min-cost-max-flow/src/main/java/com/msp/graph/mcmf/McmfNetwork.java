package com.msp.graph.mcmf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Directed capacitated &amp; costed flow network for {@link MinCostMaxFlowSolver}.
 *
 * <p>Preserves insertion order of vertices and edges for deterministic results.
 * Parallel edges between the same endpoints are supported.
 *
 * @param <T> vertex identifier type
 */
public final class McmfNetwork<T> {

    record EdgeSpec<T>(T from, T to, long capacity, long unitCost) {
    }

    private final Set<T> nodes = new LinkedHashSet<>();
    private final List<EdgeSpec<T>> edges = new ArrayList<>();

    public McmfNetwork<T> addNode(T node) {
        if (node == null) {
            throw new IllegalArgumentException("node must not be null");
        }
        nodes.add(node);
        return this;
    }

    /**
     * Adds a directed edge with non-negative capacity and signed unit cost.
     */
    public McmfNetwork<T> addEdge(T from, T to, long capacity, long unitCost) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("edge endpoints must not be null");
        }
        if (capacity < 0L) {
            throw new IllegalArgumentException("capacity must be >= 0: " + capacity);
        }
        nodes.add(from);
        nodes.add(to);
        edges.add(new EdgeSpec<>(from, to, capacity, unitCost));
        return this;
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(nodes);
    }

    List<EdgeSpec<T>> edgeSpecs() {
        return Collections.unmodifiableList(edges);
    }
}
