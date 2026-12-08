package com.msp.starter.graphmath;

import com.msp.graph.binpack.BinPackingResult;
import com.msp.graph.binpack.FirstFitDecreasingBinPacker;
import com.msp.graph.binpack.PackItem;
import com.msp.graph.dijkstra.DijkstraShortestPath;
import com.msp.graph.dijkstra.PathResult;
import com.msp.graph.dijkstra.WeightedGraph;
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

/**
 * Unified Facade Kit for {@code starter-graph-math} (Group G17 — Graph, Pathfinding,
 * Optimization, Numerical & Exact Math).
 *
 * <p>Aggregates 5 zero-dependency Java 21 modules behind a single entry point:
 * <ol>
 *     <li>{@link DijkstraShortestPath} — weighted directed/undirected shortest-path solver</li>
 *     <li>{@link KahnTopologicalSorter} — deterministic topological sort, level grouping & cycle reporting</li>
 *     <li>{@link TarjanSccDetector} — Tarjan's Strongly Connected Components & circular dependency detector</li>
 *     <li>{@link FirstFitDecreasingBinPacker} — 1D First-Fit Decreasing (FFD) bin-packing solver</li>
 *     <li>{@link Rational} — immutable arbitrary-precision exact fraction arithmetic</li>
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
}
