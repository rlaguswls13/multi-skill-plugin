package com.msp.graph.toposort;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable result of Kahn's topological sort.
 *
 * @param acyclic      {@code true} if the graph is a DAG; {@code false} if one or more cycles exist
 * @param order        deterministic lexicographical topological order (empty if cyclic)
 * @param levels       dependency level groups for parallel execution waves (empty if cyclic)
 * @param cycleMembers exact set of nodes participating in directed cycles (empty if acyclic)
 * @param <T>          node identifier type
 */
public record TopologicalSortResult<T>(
        boolean acyclic,
        List<T> order,
        List<List<T>> levels,
        Set<T> cycleMembers) {

    public TopologicalSortResult {
        Objects.requireNonNull(order, "order must not be null");
        Objects.requireNonNull(levels, "levels must not be null");
        Objects.requireNonNull(cycleMembers, "cycleMembers must not be null");

        order = List.copyOf(order);
        levels = levels.stream().map(List::copyOf).toList();
        cycleMembers = Collections.unmodifiableSet(new LinkedHashSet<>(cycleMembers));
    }
}
