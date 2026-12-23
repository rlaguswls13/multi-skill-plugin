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
import com.msp.graph.dinic.DinicMaxFlowSolver;
import com.msp.graph.dinic.FlowNetwork;
import com.msp.graph.dinic.MaxFlowMinCutResult;
import com.msp.graph.floydwarshall.FloydWarshallGraph;
import com.msp.graph.floydwarshall.FloydWarshallResult;
import com.msp.graph.floydwarshall.FloydWarshallSolver;
import com.msp.graph.hopcroftkarp.BipartiteGraph;
import com.msp.graph.hopcroftkarp.BipartiteMatchingResult;
import com.msp.graph.hopcroftkarp.HopcroftKarpMatcher;
import com.msp.graph.hopcroftkarp.MinimumVertexCover;
import com.msp.graph.hungarian.HungarianAlgorithm;
import com.msp.graph.hungarian.HungarianMode;
import com.msp.graph.hungarian.HungarianResult;
import com.msp.graph.mcmf.McmfNetwork;
import com.msp.graph.mcmf.McmfResult;
import com.msp.graph.mcmf.MinCostMaxFlowSolver;
import com.msp.graph.mst.MinimumSpanningTreeSolver;
import com.msp.graph.mst.MstGraph;
import com.msp.graph.mst.MstResult;
import com.msp.graph.spof.BridgeArticulationAnalyzer;
import com.msp.graph.spof.SpofAnalysisResult;
import com.msp.graph.spof.UndirectedGraph;
import com.msp.graph.stablemarriage.GaleShapleyMatcher;
import com.msp.graph.stablemarriage.StableMatchingResult;
import com.msp.graph.tarjanscc.TarjanSccDetector;
import com.msp.graph.toposort.DirectedGraph;
import com.msp.graph.toposort.KahnTopologicalSorter;
import com.msp.graph.toposort.TopologicalSortResult;
import com.msp.graph.centrality.BetweennessCentrality;
import com.msp.graph.cpm.CriticalPathMethodSolver;
import com.msp.graph.lca.BinaryLiftingLca;
import com.msp.graph.louvain.LouvainCommunityDetector;
import com.msp.graph.pagerank.PageRankSolver;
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
 * <p>Aggregates 15 zero-dependency Java 21 modules behind a single entry point:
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
 *     <li>{@link DinicMaxFlowSolver} — Dinic Max-Flow &amp; S/T Min-Cut solver</li>
 *     <li>{@link MinCostMaxFlowSolver} — Minimum-Cost Maximum-Flow (MCMF) logistics &amp; assignment solver</li>
 *     <li>{@link HungarianAlgorithm} — O(N^3) Hungarian (Kuhn-Munkres) optimal bipartite assignment</li>
 *     <li>{@link HopcroftKarpMatcher} — O(E*sqrt(V)) Hopcroft-Karp maximum bipartite matching &amp; Konig vertex cover</li>
 *     <li>{@link GaleShapleyMatcher} — Gale-Shapley proposer-optimal stable matching &amp; stability verifier</li>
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

    // -------------------------------------------------------------------------
    // 11. Dinic Max-Flow & Min-Cut (Batch 3)
    // -------------------------------------------------------------------------

    public static <T> FlowNetwork<T> newFlowNetwork() {
        return new FlowNetwork<>();
    }

    public static <T> MaxFlowMinCutResult<T> maxFlowMinCut(FlowNetwork<T> network, T source, T sink) {
        return DinicMaxFlowSolver.solve(network, source, sink);
    }

    // -------------------------------------------------------------------------
    // 12. Minimum-Cost Maximum-Flow (MCMF) (Batch 3)
    // -------------------------------------------------------------------------

    public static <T> McmfNetwork<T> newMcmfNetwork() {
        return new McmfNetwork<>();
    }

    public static <T> McmfResult<T> minCostMaxFlow(McmfNetwork<T> network, T source, T sink) {
        return MinCostMaxFlowSolver.solve(network, source, sink);
    }

    public static <T> McmfResult<T> minCostMaxFlow(McmfNetwork<T> network, T source, T sink, long maxFlowLimit) {
        return MinCostMaxFlowSolver.solve(network, source, sink, maxFlowLimit);
    }

    // -------------------------------------------------------------------------
    // 13. Hungarian (Kuhn-Munkres) Optimal Bipartite Assignment (Batch 3)
    // -------------------------------------------------------------------------

    public static HungarianResult hungarianMinimize(double[][] costMatrix) {
        return HungarianAlgorithm.minimize(costMatrix);
    }

    public static HungarianResult hungarianMaximize(double[][] profitMatrix) {
        return HungarianAlgorithm.maximize(profitMatrix);
    }

    public static HungarianResult hungarianSolve(double[][] matrix, HungarianMode mode) {
        return HungarianAlgorithm.solve(matrix, mode);
    }

    // -------------------------------------------------------------------------
    // 14. Hopcroft-Karp Maximum Bipartite Matching & Konig Cover (Batch 3)
    // -------------------------------------------------------------------------

    public static <L, R> BipartiteGraph<L, R> newBipartiteGraph() {
        return new BipartiteGraph<>();
    }

    public static <L, R> BipartiteMatchingResult<L, R> hopcroftKarpMatching(BipartiteGraph<L, R> graph) {
        return HopcroftKarpMatcher.findMaximumMatching(graph);
    }

    public static <L, R> MinimumVertexCover<L, R> konigMinimumVertexCover(
            BipartiteGraph<L, R> graph, Map<L, R> maximumMatching) {
        return HopcroftKarpMatcher.minimumVertexCover(graph, maximumMatching);
    }

    // -------------------------------------------------------------------------
    // 15. Gale-Shapley Stable Matching (Batch 3)
    // -------------------------------------------------------------------------

    public static <P, A> StableMatchingResult<P, A> stableMatching(
            Map<P, List<A>> proposerPreferences, Map<A, List<P>> acceptorPreferences) {
        return GaleShapleyMatcher.match(proposerPreferences, acceptorPreferences);
    }

    public static <P, A> boolean isStableMatching(
            Map<P, List<A>> proposerPreferences, Map<A, List<P>> acceptorPreferences, Map<P, A> matching) {
        return GaleShapleyMatcher.isStable(proposerPreferences, acceptorPreferences, matching);
    }

    // 16. PageRank Power Iteration (Batch 4)
    public static <T> Map<T, Double> pageRank(Map<T, ? extends Collection<T>> adjacency, double damping, int maxIterations) {
        return PageRankSolver.compute(adjacency, damping, maxIterations, 1e-9);
    }

    // 17. Louvain Community Detection
    public static LouvainCommunityDetector newLouvainDetector() {
        return new LouvainCommunityDetector();
    }

    // 18. Brandes Betweenness Centrality
    public static <T> Map<T, Double> betweennessCentrality(Map<T, ? extends Collection<T>> adjacency, boolean undirected, boolean normalized) {
        return BetweennessCentrality.compute(adjacency, undirected, normalized);
    }

    // 19. Binary Lifting LCA
    public static BinaryLiftingLca newBinaryLiftingLca(int nodeCount, int root, List<int[]> undirectedEdges) {
        return new BinaryLiftingLca(nodeCount, root, undirectedEdges);
    }

    // 20. DAG Critical Path Method (CPM)
    public static CriticalPathMethodSolver.CpmResult solveCriticalPath(List<CriticalPathMethodSolver.TaskSpec> tasks) {
        return CriticalPathMethodSolver.solve(tasks);
    }

    // 21. TSP 2-Opt Heuristic (Batch 5)
    public static com.msp.graph.tsp2opt.TspTwoOptSolver.TourResult solveTsp2Opt(double[][] distMatrix) {
        return com.msp.graph.tsp2opt.TspTwoOptSolver.solve(distMatrix);
    }

    // 22. 0/1 Knapsack DP Solver (Batch 5)
    public static com.msp.graph.knapsack.Knapsack01Solver.Solution solveKnapsack01(
            List<com.msp.graph.knapsack.Knapsack01Solver.Item> items, int capacity) {
        return com.msp.graph.knapsack.Knapsack01Solver.solve(items, capacity);
    }

    // 23. Weighted Interval Scheduler (Batch 5)
    public static com.msp.graph.intervalsched.WeightedIntervalScheduler.ScheduleResult optimizeIntervals(
            List<com.msp.graph.intervalsched.WeightedIntervalScheduler.Job> jobs) {
        return com.msp.graph.intervalsched.WeightedIntervalScheduler.optimize(jobs);
    }

    // 24. Simplex LP Solver Lite (Batch 5)
    public static com.msp.graph.simplex.SimplexLpSolverLite.LpSolution maximizeLp(
            double[] c, double[][] a, double[] b) {
        return com.msp.graph.simplex.SimplexLpSolverLite.maximize(c, a, b);
    }

    // 25. Simulated Annealing Optimizer (Batch 5)
    public static <S> com.msp.graph.simanneal.SimulatedAnnealingOptimizer.Result<S> simulatedAnnealingMinimize(
            S initial, java.util.function.ToDoubleFunction<S> energy, java.util.function.Function<S, S> neighbor,
            double initTemp, double coolingRate, int maxIterations, java.util.Random rng) {
        return com.msp.graph.simanneal.SimulatedAnnealingOptimizer.minimize(
                initial, energy, neighbor, initTemp, coolingRate, maxIterations, rng);
    }

    // 26. Genetic Algorithm Optimizer (Batch 6)
    public static <G> com.msp.graph.genetic.GeneticAlgorithmLite.EvolutionResult<G> geneticMaximize(
            int popSize, int generations, double mutationRate, int eliteCount,
            java.util.function.Supplier<G> randomGenome, java.util.function.ToDoubleFunction<G> fitnessFn,
            java.util.function.BiFunction<G, G, G> crossoverFn, java.util.function.Function<G, G> mutateFn,
            java.util.Random rng) {
        return com.msp.graph.genetic.GeneticAlgorithmLite.maximize(
                popSize, generations, mutationRate, eliteCount, randomGenome, fitnessFn, crossoverFn, mutateFn, rng);
    }

    // 27. Constraint Backtracking CSP Solver (Batch 6)
    public static <V, D> com.msp.graph.csp.ConstraintBacktrackCsp<V, D> newCspSolver() {
        return new com.msp.graph.csp.ConstraintBacktrackCsp<>();
    }

    // 28. Graphviz DOT & Mermaid Exporter (Batch 6)
    public static com.msp.graph.graphexport.GraphDotMermaidExporter newGraphExporter(boolean directed) {
        return new com.msp.graph.graphexport.GraphDotMermaidExporter(directed);
    }

    // 29. Sparse Matrix CSR (Batch 6)
    public static com.msp.math.sparsecrs.SparseMatrixCsr sparseMatrixFromDense(double[][] dense) {
        return com.msp.math.sparsecrs.SparseMatrixCsr.fromDense(dense);
    }

    // 30. LU & Cholesky Decomposition (Batch 6)
    public static double[] solveLinearSystemLu(double[][] a, double[] b) {
        return com.msp.math.decomp.LuCholeskyDecomposition.solveLu(a, b);
    }

    public static double[][] choleskyDecompose(double[][] spd) {
        return com.msp.math.decomp.LuCholeskyDecomposition.cholesky(spd);
    }

    // 31. Householder QR & Power Eigenvalue (Batch 7)
    public static com.msp.math.qreigen.QrEigenvaluePowerSolver.QrResult qrDecompose(double[][] matrix) {
        return com.msp.math.qreigen.QrEigenvaluePowerSolver.decomposeQr(matrix);
    }

    // 32. Low-Rank SVD Approximator (Batch 7)
    public static com.msp.math.svdlite.LowRankSvdApproximator.SvdResult svdLowRank(
            double[][] matrix, int rank, int maxIterations) {
        return com.msp.math.svdlite.LowRankSvdApproximator.decompose(matrix, rank, maxIterations);
    }

    // 33. 1D Cooley-Tukey FFT (Batch 7)
    public static com.msp.math.fft1d.CooleyTukeyFft1D.Complex[] fft1d(double[] signal) {
        return com.msp.math.fft1d.CooleyTukeyFft1D.fft(signal);
    }

    // 34. Polynomial Newton-Raphson Solver (Batch 7)
    public static com.msp.math.polynewton.PolynomialNewtonSolver polynomial(double... descendingCoeffs) {
        return new com.msp.math.polynewton.PolynomialNewtonSolver(descendingCoeffs);
    }

    // 35. Natural Cubic Spline Interpolator (Batch 7)
    public static com.msp.math.cubicspline.NaturalCubicSplineInterpolator fitCubicSpline(double[] x, double[] y) {
        return com.msp.math.cubicspline.NaturalCubicSplineInterpolator.fit(x, y);
    }

    // 36. Numerical Definite Integrator (Batch 8)
    public static double integrateSimpson(java.util.function.DoubleUnaryOperator f, double a, double b, int intervals) {
        return com.msp.math.integrator.NumericalIntegrator.simpson(f, a, b, intervals);
    }

    // 37. Runge-Kutta RK4 ODE Solver (Batch 8)
    public static double solveOdeRk4(
            java.util.function.DoubleBinaryOperator dydt, double t0, double y0, double tEnd, int steps) {
        return com.msp.math.rk4.RungeKuttaRk4Solver.solveScalarFinal(dydt, t0, y0, tEnd, steps);
    }

    // 38. Arbitrary-Precision BigDecimal Transcendental (Batch 8)
    public static java.math.BigDecimal bigDecimalExp(java.math.BigDecimal x, java.math.MathContext mc) {
        return com.msp.math.bigtrans.BigDecimalTranscendental.exp(x, mc);
    }

    // 39. Complex Number Algebra (Batch 8)
    public static com.msp.math.complex.ComplexNumber complex(double re, double im) {
        return com.msp.math.complex.ComplexNumber.of(re, im);
    }

    // 40. 3D Rotation Quaternion (Batch 8)
    public static com.msp.math.quaternion.Quaternion quaternionFromAxisAngle(
            double ax, double ay, double az, double angleRad) {
        return com.msp.math.quaternion.Quaternion.fromAxisAngle(ax, ay, az, angleRad);
    }

    // 41–45. Batch 9 Expansion
    public static List<com.msp.math.convexhull.ConvexHullAndrew2D.Point2D> convexHull2d(
            List<com.msp.math.convexhull.ConvexHullAndrew2D.Point2D> points) {
        return com.msp.math.convexhull.ConvexHullAndrew2D.computeHull(points);
    }

    public static double polygonArea(List<com.msp.math.polygon2d.PolygonAreaCentroid.Point2D> vertices) {
        return com.msp.math.polygon2d.PolygonAreaCentroid.area(vertices);
    }

    public static java.util.Optional<com.msp.math.seginter.LineSegmentIntersection.Point2D> segmentIntersection(
            com.msp.math.seginter.LineSegmentIntersection.Segment2D a,
            com.msp.math.seginter.LineSegmentIntersection.Segment2D b) {
        return com.msp.math.seginter.LineSegmentIntersection.intersectionPoint(a, b);
    }

    public static com.msp.math.voronoi2d.VoronoiNearestRegion2D newVoronoi2d(
            List<com.msp.math.voronoi2d.VoronoiNearestRegion2D.Site> sites) {
        return new com.msp.math.voronoi2d.VoronoiNearestRegion2D(sites);
    }

    public static boolean isPrime64(long n) {
        return com.msp.math.primes.PrimeMillerRabinSieve.isPrime(n);
    }

    public static List<Integer> sievePrimesUpTo(int limit) {
        return com.msp.math.primes.PrimeMillerRabinSieve.primesUpTo(limit);
    }

    // 46–50. Batch 10 Expansion
    public static com.msp.math.combo.ModularCombinatorics newModularCombinatorics(int maxN, long primeMod) {
        return new com.msp.math.combo.ModularCombinatorics(maxN, primeMod);
    }

    public static com.msp.math.crt.ChineseRemainderTheoremSolver.Solution solveCrt(long[] remainders, long[] moduli) {
        return com.msp.math.crt.ChineseRemainderTheoremSolver.solve(remainders, moduli);
    }

    public static double[] smoothSavitzkyGolay5(double[] signal) {
        return com.msp.math.savgol.SavitzkyGolaySmoother.smooth5(signal);
    }

    public static double dtwDistance(double[] a, double[] b) {
        return com.msp.math.dtw.DynamicTimeWarpingDistance.distance(a, b);
    }

    public static com.msp.math.dimunit.UnitDimensionalAnalyzer.Quantity siQuantity(
            double value, com.msp.math.dimunit.UnitDimensionalAnalyzer.Dimension dim) {
        return new com.msp.math.dimunit.UnitDimensionalAnalyzer.Quantity(value, dim);
    }
}
