package com.msp.graph.hopcroftkarp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Result of {@link HopcroftKarpMatcher#findMaximumMatching(BipartiteGraph)}.
 *
 * @param matchingSize       cardinality of the maximum matching
 * @param leftToRight        matched left-to-right vertex pairs in deterministic order
 * @param rightToLeft        matched right-to-left vertex pairs in deterministic order
 * @param minimumVertexCover Konig's theorem minimum vertex cover of equal cardinality
 * @param <L>                left vertex type
 * @param <R>                right vertex type
 */
public record BipartiteMatchingResult<L, R>(
        int matchingSize,
        Map<L, R> leftToRight,
        Map<R, L> rightToLeft,
        MinimumVertexCover<L, R> minimumVertexCover
) {
    public BipartiteMatchingResult {
        Objects.requireNonNull(leftToRight, "leftToRight must not be null");
        Objects.requireNonNull(rightToLeft, "rightToLeft must not be null");
        Objects.requireNonNull(minimumVertexCover, "minimumVertexCover must not be null");
        leftToRight = Collections.unmodifiableMap(new LinkedHashMap<>(leftToRight));
        rightToLeft = Collections.unmodifiableMap(new LinkedHashMap<>(rightToLeft));
    }
}
