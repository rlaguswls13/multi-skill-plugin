package com.msp.graph.astar;

import java.util.Objects;

/**
 * Immutable 2D integer grid coordinate with built-in admissible distance heuristics.
 *
 * @param x horizontal coordinate (column)
 * @param y vertical coordinate (row)
 */
public record GridPoint(int x, int y) {

    /**
     * L1 (Manhattan) distance — admissible and consistent for 4-directional unit-cost grids.
     */
    public static double manhattanDistance(GridPoint a, GridPoint b) {
        Objects.requireNonNull(a, "First point must not be null");
        Objects.requireNonNull(b, "Second point must not be null");
        return Math.abs((long) a.x - b.x) + Math.abs((long) a.y - b.y);
    }

    /**
     * L2 (Euclidean) distance — admissible and consistent for 8-directional / continuous 2D space.
     */
    public static double euclideanDistance(GridPoint a, GridPoint b) {
        Objects.requireNonNull(a, "First point must not be null");
        Objects.requireNonNull(b, "Second point must not be null");
        return Math.hypot((double) a.x - b.x, (double) a.y - b.y);
    }

    /**
     * L-infinity (Chebyshev) distance — admissible for 8-directional uniform-cost grids.
     */
    public static double chebyshevDistance(GridPoint a, GridPoint b) {
        Objects.requireNonNull(a, "First point must not be null");
        Objects.requireNonNull(b, "Second point must not be null");
        return Math.max(Math.abs((long) a.x - b.x), Math.abs((long) a.y - b.y));
    }
}
