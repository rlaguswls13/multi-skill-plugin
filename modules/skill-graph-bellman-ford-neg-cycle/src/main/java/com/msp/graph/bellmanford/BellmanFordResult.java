package com.msp.graph.bellmanford;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable result of running Bellman-Ford shortest-path search from a single source node.
 *
 * <p>When a negative-weight cycle is reachable from {@code source}, {@link #hasNegativeCycle()}
 * returns {@code true} and {@link #negativeCyclePath()} returns the closed cycle
 * {@code [v0, v1, ..., vk, v0]}.
 *
 * @param <T> node identifier type
 */
public final class BellmanFordResult<T> {

    private final T source;
    private final boolean hasNegativeCycle;
    private final List<T> negativeCyclePath;
    private final Map<T, Double> distances;
    private final Map<T, T> predecessors;

    private BellmanFordResult(
            T source,
            boolean hasNegativeCycle,
            List<T> negativeCyclePath,
            Map<T, Double> distances,
            Map<T, T> predecessors) {
        this.source = Objects.requireNonNull(source, "Source must not be null");
        this.hasNegativeCycle = hasNegativeCycle;
        this.negativeCyclePath = List.copyOf(negativeCyclePath);
        this.distances = Collections.unmodifiableMap(new LinkedHashMap<>(distances));
        this.predecessors = Collections.unmodifiableMap(new LinkedHashMap<>(predecessors));
    }

    static <T> BellmanFordResult<T> solved(T source, Map<T, Double> distances, Map<T, T> predecessors) {
        return new BellmanFordResult<>(source, false, List.of(), distances, predecessors);
    }

    static <T> BellmanFordResult<T> negativeCycle(T source, List<T> cyclePath) {
        return new BellmanFordResult<>(source, true, cyclePath, Map.of(), Map.of());
    }

    public T source() {
        return source;
    }

    public boolean hasNegativeCycle() {
        return hasNegativeCycle;
    }

    /**
     * Returns the detected negative-weight cycle as a closed path {@code [v0, v1, ..., v0]},
     * or an empty list if no negative-weight cycle is reachable from {@link #source()}.
     */
    public List<T> negativeCyclePath() {
        return negativeCyclePath;
    }

    /**
     * Returns an unmodifiable map of reachable nodes to their shortest distances from {@link #source()},
     * or an empty map if {@link #hasNegativeCycle()} is {@code true}.
     */
    public Map<T, Double> distances() {
        return distances;
    }

    /**
     * Returns the shortest distance from {@link #source()} to {@code target}, or {@link Optional#empty()}
     * if a negative cycle was detected or {@code target} is unreachable.
     */
    public Optional<Double> distanceTo(T target) {
        Objects.requireNonNull(target, "Target must not be null");
        if (hasNegativeCycle) {
            return Optional.empty();
        }
        return Optional.ofNullable(distances.get(target));
    }

    /**
     * Reconstructs the shortest path from {@link #source()} to {@code target}, or returns
     * {@link Optional#empty()} if a negative cycle was detected or {@code target} is unreachable.
     */
    public Optional<List<T>> shortestPathTo(T target) {
        Objects.requireNonNull(target, "Target must not be null");
        if (hasNegativeCycle || !distances.containsKey(target)) {
            return Optional.empty();
        }

        List<T> path = new ArrayList<>();
        Set<T> visited = new HashSet<>();
        T cursor = target;
        while (cursor != null) {
            if (!visited.add(cursor)) {
                return Optional.empty();
            }
            path.add(cursor);
            if (cursor.equals(source)) {
                break;
            }
            cursor = predecessors.get(cursor);
        }
        if (path.isEmpty() || !path.get(path.size() - 1).equals(source)) {
            return Optional.empty();
        }
        Collections.reverse(path);
        return Optional.of(List.copyOf(path));
    }
}
