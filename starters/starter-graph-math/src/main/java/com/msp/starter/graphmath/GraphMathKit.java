package com.msp.starter.graphmath;

import com.msp.graph.astar.AStarGraph;
import com.msp.graph.astar.AStarHeuristicRouter;
import com.msp.graph.astar.AStarResult;
import com.msp.graph.astar.GridPoint;
import com.msp.graph.bellmanford.BellmanFordGraph;
import com.msp.graph.bellmanford.BellmanFordResult;
import com.msp.graph.bellmanford.BellmanFordSolver;
import com.msp.graph.binpack.BinPackingResult;
import com.msp.graph.binpack.FirstFitDecreasingBinPacker;
import com.msp.graph.binpack.PackItem;
import com.msp.graph.dijkstra.DijkstraShortestPath;
import com.msp.graph.dijkstra.PathResult;
import com.msp.graph.dijkstra.WeightedGraph;
import com.msp.graph.floydwarshall.FloydWarshallGraph;
import com.msp.graph.floydwarshall.FloydWarshallResult;
import com.msp.graph.floydwarshall.FloydWarshallSolver;
import com.msp.graph.mst.MinimumSpanningTreeSolver;
import com.msp.graph.mst.MstGraph;
import com.msp.graph.mst.MstResult;
import com.msp.graph.spof.BridgeArticulationAnalyzer;
import com.msp.graph.spof.SpofAnalysisResult;
import com.msp.graph.spof.UndirectedGraph;
import com.msp.graph.tarjanscc.TarjanSccDetector;
import com.msp.graph.toposort.DirectedGraph;
import com.msp.graph.toposort.KahnTopologicalSorter;
import com.msp.graph.toposort.TopologicalSortResult;
import com.msp.math.rational.Rational;

import java.math.BigInteger;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleBiFunction;

/**
 * Unified Facade Kit for {@code starter-graph-math} (Group G17 — Graph, Pathfinding,
 * Optimization, Numerical & Exact Math).
 *
 * <p>Aggregates 10 zero-dependency Java 21 modules behind a single entry point:
 * <ol>
 *     <li>{@link DijkstraShortestPath} — weighted directed/undirected shortest-path solver</li>
 *     <li>{@link KahnTopologicalSorter} — deterministic topological sort, level grouping &amp; cycle reporting</li>
 *     <li>{@link TarjanSccDetector} — Tarjan's Strongly Connected Components &amp; circular dependency detector</li>
 *     <li>{@link FirstFitDecreasingBinPacker} — 1D First-Fit Decreasing (FFD) bin-packing solver</li>
 *     <li>{@link Rational} — immutable arbitrary-precision exact fraction arithmetic</li>
 *     <li>{@link AStarHeuristicRouter} — generic A* heuristic shortest-path &amp; 2D grid router</li>
 *     <li>{@link BellmanFordSolver} — negative-weight shortest-path &amp; negative-cycle extractor</li>
 *     <li>{@link FloydWarshallSolver} — all-pairs shortest-path matrix, path reconstruction &amp; cycle detector</li>
 *     <li>{@link BridgeArticulationAnalyzer} — O(V+E) Tarjan SPOF articulation points &amp; bridges analyzer</li>
 *     <li>{@link MinimumSpanningTreeSolver} — Kruskal (Union-Find) &amp; Prim (PriorityQueue) MST solver</li>
 * </ol>
 */
public final class GraphMathKit {

    private GraphMathKit() {
    }

    // -------------------------------------------------------------------------
    // 1. Dijkstra Shortest Path
    // -------------------------------------------------------------------------

    public static <T> WeightedGraph<T> newWeightedGraph() {
        return new WeightedGraph<>();
    }

    public static <T> Optional<PathResult<T>> shortestPath(WeightedGraph<T> graph, T start, T target) {
        return DijkstraShortestPath.shortestPath(graph, start, target);
    }

    public static <T> Map<T, PathResult<T>> shortestPathsFrom(WeightedGraph<T> graph, T start) {
        return DijkstraShortestPath.shortestPathsFrom(graph, start);
    }

    // -------------------------------------------------------------------------
    // 2. Kahn Topological Sort
    // -------------------------------------------------------------------------

    public static <T> DirectedGraph<T> newDirectedGraph() {
        return new DirectedGraph<>();
    }

    public static <T extends Comparable<? super T>> TopologicalSortResult<T> topologicalSort(DirectedGraph<T> graph) {
        return KahnTopologicalSorter.sort(graph);
    }

    public static <T> TopologicalSortResult<T> topologicalSort(
            DirectedGraph<T> graph, Comparator<? super T> comparator) {
        return KahnTopologicalSorter.sort(graph, comparator);
    }

    // -------------------------------------------------------------------------
    // 3. Tarjan Strongly Connected Components (SCC)
    // -------------------------------------------------------------------------

    public static <T> TarjanSccDetector<T> newTarjanDetector() {
        return new TarjanSccDetector<>();
    }

    public static <T> List<Set<T>> findSccs(Map<T, ? extends Collection<T>> adjacency) {
        return TarjanSccDetector.fromAdjacency(adjacency).findSccs();
    }

    public static <T> List<Set<T>> findCyclicComponents(Map<T, ? extends Collection<T>> adjacency) {
        return TarjanSccDetector.fromAdjacency(adjacency).findCyclicComponents();
    }

    // -------------------------------------------------------------------------
    // 4. First-Fit Decreasing (FFD) Bin Packing
    // -------------------------------------------------------------------------

    public static <T> PackItem<T> packItem(T item, double size) {
        return new PackItem<>(item, size);
    }

    public static <T> BinPackingResult<T> packBins(List<PackItem<T>> items, double binCapacity) {
        return FirstFitDecreasingBinPacker.pack(items, binCapacity);
    }

    // -------------------------------------------------------------------------
    // 5. Exact Rational Arithmetic
    // -------------------------------------------------------------------------

    public static Rational rational(long numerator, long denominator) {
        return Rational.of(numerator, denominator);
    }

    public static Rational rational(BigInteger numerator, BigInteger denominator) {
        return Rational.of(numerator, denominator);
    }

    public static Rational parseRational(String text) {
        return Rational.parse(text);
    }

    // -------------------------------------------------------------------------
    // 6. A* Heuristic Shortest-Path Router (Batch 2)
    // -------------------------------------------------------------------------

    public static <T> AStarGraph<T> newAStarGraph() {
        return new AStarGraph<>();
    }

    public static AStarGraph<GridPoint> aStarGrid(
            int width, int height, Set<GridPoint> obstacles, boolean allowDiagonal) {
        return AStarHeuristicRouter.buildGridGraph(width, height, obstacles, allowDiagonal);
    }

    public static <T> Optional<AStarResult<T>> aStarPath(
            AStarGraph<T> graph, T start, T goal, ToDoubleBiFunction<T, T> heuristic) {
        return AStarHeuristicRouter.findPath(graph, start, goal, heuristic);
    }

    public static Optional<AStarResult<GridPoint>> aStarGridPath(
            AStarGraph<GridPoint> grid, GridPoint start, GridPoint goal, boolean allowDiagonal) {
        ToDoubleBiFunction<GridPoint, GridPoint> heuristic = allowDiagonal
                ? GridPoint::euclideanDistance
                : GridPoint::manhattanDistance;
        return AStarHeuristicRouter.findPath(grid, start, goal, heuristic);
    }

    // -------------------------------------------------------------------------
    // 7. Bellman-Ford Negative-Weight Shortest Path & Cycle Detector (Batch 2)
    // -------------------------------------------------------------------------

    public static <T> BellmanFordGraph<T> newBellmanFordGraph() {
        return new BellmanFordGraph<>();
    }

    public static <T> BellmanFordResult<T> bellmanFord(BellmanFordGraph<T> graph, T source) {
        return BellmanFordSolver.solve(graph, source);
    }

    // -------------------------------------------------------------------------
    // 8. Floyd-Warshall All-Pairs Shortest Path (Batch 2)
    // -------------------------------------------------------------------------

    public static <T> FloydWarshallGraph<T> newFloydWarshallGraph() {
        return new FloydWarshallGraph<>();
    }

    public static <T> FloydWarshallResult<T> floydWarshall(FloydWarshallGraph<T> graph) {
        return FloydWarshallSolver.solve(graph);
    }

    // -------------------------------------------------------------------------
    // 9. Bridge & Articulation Point SPOF Analyzer (Batch 2)
    // -------------------------------------------------------------------------

    public static <T> UndirectedGraph<T> newUndirectedGraph() {
        return new UndirectedGraph<>();
    }

    public static <T> SpofAnalysisResult<T> analyzeSpof(UndirectedGraph<T> graph) {
        return BridgeArticulationAnalyzer.analyze(graph);
    }

    // -------------------------------------------------------------------------
    // 10. Kruskal & Prim Minimum Spanning Tree (Batch 2)
    // -------------------------------------------------------------------------

    public static <T> MstGraph<T> newMstGraph() {
        return new MstGraph<>();
    }

    public static <T> MstResult<T> kruskalMst(MstGraph<T> graph) {
        return MinimumSpanningTreeSolver.kruskal(graph);
    }

    public static <T> MstResult<T> primMst(MstGraph<T> graph) {
        return MinimumSpanningTreeSolver.prim(graph);
    }
}
