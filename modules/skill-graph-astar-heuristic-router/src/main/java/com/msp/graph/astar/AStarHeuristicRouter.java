package com.msp.graph.astar;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;

/**
 * Pure Java 21 generic A* (A-Star) heuristic shortest-path router.
 *
 * <p>Supports explicit {@link AStarGraph} instances, implicit neighbor-expansion functions,
 * and 2D grid graphs with Manhattan/Euclidean heuristics.
 */
public final class AStarHeuristicRouter {

    private static final double SQRT_2 = Math.sqrt(2.0);

    private AStarHeuristicRouter() {
    }

    /**
     * Computes the shortest path from {@code start} to {@code goal} in {@code graph}
     * guided by the given {@code heuristic}.
     *
     * @param graph     weighted graph with non-negative edge weights
     * @param start     starting node
     * @param goal      target node
     * @param heuristic admissible heuristic estimating remaining cost from {@code (current, goal)}
     * @param <T>       node type
     * @return shortest path result, or {@link Optional#empty()} if unreachable or not present
     */
    public static <T> Optional<AStarResult<T>> findPath(
            AStarGraph<T> graph,
            T start,
            T goal,
            ToDoubleBiFunction<T, T> heuristic) {
        Objects.requireNonNull(graph, "Graph must not be null");
        Objects.requireNonNull(start, "Start node must not be null");
        Objects.requireNonNull(goal, "Goal node must not be null");
        Objects.requireNonNull(heuristic, "Heuristic must not be null");

        if (!graph.containsNode(start) || !graph.containsNode(goal)) {
            return Optional.empty();
        }
        return findPath(start, goal, graph::edgesFrom, heuristic);
    }

    /**
     * Computes the shortest path from {@code start} to {@code goal} over an implicit graph
     * defined by a neighbor-expansion function.
     *
     * @param start     starting node
     * @param goal      target node
     * @param neighbors function returning outgoing {@link AStarEdge}s from a node
     * @param heuristic admissible heuristic estimating remaining cost from {@code (current, goal)}
     * @param <T>       node type
     * @return shortest path result, or {@link Optional#empty()} if {@code goal} is unreachable
     */
    public static <T> Optional<AStarResult<T>> findPath(
            T start,
            T goal,
            Function<T, ? extends Collection<AStarEdge<T>>> neighbors,
            ToDoubleBiFunction<T, T> heuristic) {
        Objects.requireNonNull(start, "Start node must not be null");
        Objects.requireNonNull(goal, "Goal node must not be null");
        Objects.requireNonNull(neighbors, "Neighbors function must not be null");
        Objects.requireNonNull(heuristic, "Heuristic must not be null");

        double startH = evaluateHeuristic(heuristic, start, goal);
        if (start.equals(goal)) {
            return Optional.of(new AStarResult<>(List.of(start), 0.0, 0));
        }

        Map<T, Double> gScore = new HashMap<>();
        Map<T, T> cameFrom = new HashMap<>();
        Set<T> closed = new HashSet<>();

        PriorityQueue<OpenEntry<T>> open = new PriorityQueue<>((a, b) -> {
            int cmp = Double.compare(a.fScore, b.fScore);
            if (cmp != 0) {
                return cmp;
            }
            return Double.compare(a.hScore, b.hScore);
        });

        gScore.put(start, 0.0);
        open.add(new OpenEntry<>(start, 0.0, startH, startH));

        int expandedNodes = 0;

        while (!open.isEmpty()) {
            OpenEntry<T> current = open.poll();
            if (closed.contains(current.node)) {
                continue;
            }
            double bestKnownG = gScore.getOrDefault(current.node, Double.POSITIVE_INFINITY);
            if (current.gScore > bestKnownG) {
                continue;
            }

            if (current.node.equals(goal)) {
                List<T> path = reconstructPath(cameFrom, goal);
                return Optional.of(new AStarResult<>(path, current.gScore, expandedNodes));
            }

            closed.add(current.node);
            expandedNodes++;

            Collection<AStarEdge<T>> outgoing = neighbors.apply(current.node);
            if (outgoing == null) {
                continue;
            }
            for (AStarEdge<T> edge : outgoing) {
                Objects.requireNonNull(edge, "Edge must not be null");
                T neighbor = edge.target();
                if (closed.contains(neighbor)) {
                    continue;
                }
                double tentativeG = current.gScore + edge.weight();
                if (tentativeG < gScore.getOrDefault(neighbor, Double.POSITIVE_INFINITY)) {
                    double h = evaluateHeuristic(heuristic, neighbor, goal);
                    gScore.put(neighbor, tentativeG);
                    cameFrom.put(neighbor, current.node);
                    open.add(new OpenEntry<>(neighbor, tentativeG, h, tentativeG + h));
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Builds a 2D grid graph of size {@code width x height} excluding {@code obstacles}.
     *
     * <p>Cardinal moves have cost {@code 1.0}; when {@code allowDiagonal} is {@code true},
     * diagonal moves have cost {@code sqrt(2)}.
     *
     * @param width         grid width (must be {@code > 0})
     * @param height        grid height (must be {@code > 0})
     * @param obstacles     set of blocked cells (may be empty, must not be null)
     * @param allowDiagonal whether 8-directional diagonal movement is allowed
     * @return constructed {@link AStarGraph} of passable {@link GridPoint}s
     */
    public static AStarGraph<GridPoint> buildGridGraph(
            int width,
            int height,
            Set<GridPoint> obstacles,
            boolean allowDiagonal) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException(
                    "Grid dimensions must be positive, got: " + width + "x" + height);
        }
        Objects.requireNonNull(obstacles, "Obstacles set must not be null");

        AStarGraph<GridPoint> graph = new AStarGraph<>();
        int[][] cardinalDirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int[][] diagonalDirs = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                GridPoint current = new GridPoint(x, y);
                if (obstacles.contains(current)) {
                    continue;
                }
                graph.addNode(current);

                for (int[] d : cardinalDirs) {
                    int nx = x + d[0];
                    int ny = y + d[1];
                    if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                        GridPoint next = new GridPoint(nx, ny);
                        if (!obstacles.contains(next)) {
                            graph.addDirectedEdge(current, next, 1.0);
                        }
                    }
                }

                if (allowDiagonal) {
                    for (int[] d : diagonalDirs) {
                        int nx = x + d[0];
                        int ny = y + d[1];
                        if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                            GridPoint next = new GridPoint(nx, ny);
                            if (!obstacles.contains(next)) {
                                graph.addDirectedEdge(current, next, SQRT_2);
                            }
                        }
                    }
                }
            }
        }
        return graph;
    }

    private static <T> double evaluateHeuristic(ToDoubleBiFunction<T, T> heuristic, T from, T goal) {
        double h = heuristic.applyAsDouble(from, goal);
        if (!Double.isFinite(h) || h < 0.0) {
            throw new IllegalArgumentException(
                    "Heuristic value must be finite and non-negative, got: " + h);
        }
        return h;
    }

    private static <T> List<T> reconstructPath(Map<T, T> cameFrom, T goal) {
        List<T> path = new ArrayList<>();
        T cursor = goal;
        while (cursor != null) {
            path.add(cursor);
            cursor = cameFrom.get(cursor);
        }
        Collections.reverse(path);
        return path;
    }

    private record OpenEntry<T>(T node, double gScore, double hScore, double fScore) {
    }
}
