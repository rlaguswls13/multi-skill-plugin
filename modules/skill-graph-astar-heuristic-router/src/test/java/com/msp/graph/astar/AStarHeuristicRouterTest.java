package com.msp.graph.astar;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AStarHeuristicRouterTest {

    @Test
    void findsOptimalPathOn2DGridWithManhattanHeuristicAndExpandsFewerNodesThanDijkstra() {
        Set<GridPoint> wall = Set.of(
                new GridPoint(2, 0),
                new GridPoint(2, 1),
                new GridPoint(2, 2),
                new GridPoint(2, 3)
        );
        AStarGraph<GridPoint> grid = AStarHeuristicRouter.buildGridGraph(6, 6, wall, false);
        GridPoint start = new GridPoint(0, 0);
        GridPoint goal = new GridPoint(5, 0);

        AStarResult<GridPoint> aStar = AStarHeuristicRouter
                .findPath(grid, start, goal, GridPoint::manhattanDistance)
                .orElseThrow();
        AStarResult<GridPoint> dijkstra = AStarHeuristicRouter
                .findPath(grid, start, goal, (a, b) -> 0.0)
                .orElseThrow();

        assertEquals(dijkstra.totalCost(), aStar.totalCost(), 1e-9);
        assertEquals(13.0, aStar.totalCost(), 1e-9);
        assertEquals(start, aStar.path().get(0));
        assertEquals(goal, aStar.path().get(aStar.path().size() - 1));
        assertTrue(aStar.expandedNodes() <= dijkstra.expandedNodes());
    }

    @Test
    void findsDiagonalPathWithEuclideanHeuristic() {
        AStarGraph<GridPoint> grid = AStarHeuristicRouter.buildGridGraph(5, 5, Set.of(), true);
        GridPoint start = new GridPoint(0, 0);
        GridPoint goal = new GridPoint(4, 4);

        AStarResult<GridPoint> result = AStarHeuristicRouter
                .findPath(grid, start, goal, GridPoint::euclideanDistance)
                .orElseThrow();

        assertEquals(4 * Math.sqrt(2.0), result.totalCost(), 1e-9);
        assertEquals(4, result.hopCount());
        assertEquals(List.of(
                new GridPoint(0, 0),
                new GridPoint(1, 1),
                new GridPoint(2, 2),
                new GridPoint(3, 3),
                new GridPoint(4, 4)
        ), result.path());
    }

    @Test
    void routesGenericWeightedGraphWithCustomHeuristic() {
        AStarGraph<String> graph = new AStarGraph<String>()
                .addDirectedEdge("S", "A", 1.5)
                .addDirectedEdge("A", "B", 2.0)
                .addDirectedEdge("B", "G", 3.0)
                .addDirectedEdge("S", "C", 2.0)
                .addDirectedEdge("C", "G", 10.0);

        AStarResult<String> result = AStarHeuristicRouter
                .findPath(graph, "S", "G", (u, v) -> 0.0)
                .orElseThrow();

        assertEquals(List.of("S", "A", "B", "G"), result.path());
        assertEquals(6.5, result.totalCost(), 1e-9);
        assertEquals(3, result.hopCount());
    }

    @Test
    void returnsEmptyWhenGoalIsUnreachableOrMissing() {
        Set<GridPoint> fullWall = Set.of(
                new GridPoint(1, 0),
                new GridPoint(1, 1),
                new GridPoint(1, 2)
        );
        AStarGraph<GridPoint> grid = AStarHeuristicRouter.buildGridGraph(3, 3, fullWall, false);

        Optional<AStarResult<GridPoint>> blocked = AStarHeuristicRouter.findPath(
                grid, new GridPoint(0, 1), new GridPoint(2, 1), GridPoint::manhattanDistance);
        assertTrue(blocked.isEmpty());

        Optional<AStarResult<GridPoint>> missingNode = AStarHeuristicRouter.findPath(
                grid, new GridPoint(0, 0), new GridPoint(10, 10), GridPoint::manhattanDistance);
        assertTrue(missingNode.isEmpty());
    }

    @Test
    void handlesStartEqualsGoalWithZeroCost() {
        AStarGraph<String> graph = new AStarGraph<String>().addNode("HUB");
        AStarResult<String> result = AStarHeuristicRouter
                .findPath(graph, "HUB", "HUB", (a, b) -> 0.0)
                .orElseThrow();

        assertEquals(List.of("HUB"), result.path());
        assertEquals(0.0, result.totalCost(), 1e-9);
        assertEquals(0, result.expandedNodes());
    }

    @Test
    void rejectsInvalidWeightsHeuristicsAndArguments() {
        AStarGraph<String> graph = new AStarGraph<String>().addDirectedEdge("A", "B", 1.0);

        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "C", -1.0));
        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "C", Double.NaN));
        assertThrows(IllegalArgumentException.class, () ->
                AStarHeuristicRouter.findPath(graph, "A", "B", (u, v) -> -0.5));
        assertThrows(IllegalArgumentException.class, () ->
                AStarHeuristicRouter.findPath(graph, "A", "B", (u, v) -> Double.POSITIVE_INFINITY));
        assertThrows(NullPointerException.class, () ->
                AStarHeuristicRouter.findPath(null, "A", "B", (u, v) -> 0.0));
    }
}
