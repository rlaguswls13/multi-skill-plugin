package com.msp.graph.hopcroftkarp;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Minimum Vertex Cover of a bipartite graph derived via Konig's theorem.
 *
 * <p>Every edge {@code (u, v)} in the bipartite graph has {@code u ∈ leftCover} or {@code v ∈ rightCover},
 * and {@code leftCover.size() + rightCover.size()} equals the maximum matching cardinality.
 *
 * @param leftCover  selected vertices from the left partition
 * @param rightCover selected vertices from the right partition
 * @param <L>        left vertex type
 * @param <R>        right vertex type
 */
public record MinimumVertexCover<L, R>(Set<L> leftCover, Set<R> rightCover) {

    public MinimumVertexCover {
        Objects.requireNonNull(leftCover, "leftCover must not be null");
        Objects.requireNonNull(rightCover, "rightCover must not be null");
        leftCover = Collections.unmodifiableSet(new LinkedHashSet<>(leftCover));
        rightCover = Collections.unmodifiableSet(new LinkedHashSet<>(rightCover));
    }

    public int size() {
        return leftCover.size() + rightCover.size();
    }
}
