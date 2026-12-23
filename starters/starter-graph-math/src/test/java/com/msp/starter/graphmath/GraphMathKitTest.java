package com.msp.starter.graphmath;

import com.msp.graph.astar.AStarGraph;
import com.msp.graph.astar.AStarResult;
import com.msp.graph.astar.GridPoint;
import com.msp.graph.bellmanford.BellmanFordGraph;
import com.msp.graph.bellmanford.BellmanFordResult;
import com.msp.graph.binpack.BinPackingResult;
import com.msp.graph.binpack.PackItem;
import com.msp.graph.dijkstra.PathResult;
import com.msp.graph.dijkstra.WeightedGraph;
import com.msp.graph.dinic.FlowNetwork;
import com.msp.graph.dinic.MaxFlowMinCutResult;
import com.msp.graph.floydwarshall.FloydWarshallGraph;
import com.msp.graph.floydwarshall.FloydWarshallResult;
import com.msp.graph.hopcroftkarp.BipartiteGraph;
import com.msp.graph.hopcroftkarp.BipartiteMatchingResult;
import com.msp.graph.hungarian.HungarianResult;
import com.msp.graph.mcmf.McmfNetwork;
import com.msp.graph.mcmf.McmfResult;
import com.msp.graph.mst.MstEdge;
import com.msp.graph.mst.MstGraph;
import com.msp.graph.mst.MstResult;
import com.msp.graph.spof.SpofAnalysisResult;
import com.msp.graph.spof.UndirectedEdge;
import com.msp.graph.spof.UndirectedGraph;
import com.msp.graph.stablemarriage.StableMatchingResult;
import com.msp.graph.toposort.DirectedGraph;
import com.msp.graph.toposort.TopologicalSortResult;
import com.msp.math.rational.Rational;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GraphMathKitTest {

    @Test
    void routesLowestLatencyNetworkPathViaDijkstraFacade() {
        WeightedGraph<String> network = GraphMathKit.<String>newWeightedGraph()
                .addDirectedEdge("edge-kr", "hub-jp", 32.5)
                .addDirectedEdge("hub-jp", "us-west", 95.0)
                .addDirectedEdge("edge-kr", "us-west", 145.0)
                .addDirectedEdge("us-west", "us-east", 62.5);

        PathResult<String> route = GraphMathKit.shortestPath(network, "edge-kr", "us-east").orElseThrow();
        Map<String, PathResult<String>> allFromEdge = GraphMathKit.shortestPathsFrom(network, "edge-kr");

        assertEquals(List.of("edge-kr", "hub-jp", "us-west", "us-east"), route.nodes());
        assertEquals(190.0, route.totalCost(), 1e-9);
        assertEquals(4, allFromEdge.size());
    }

    @Test
    void schedulesBuildPipelineWavesViaKahnTopologicalSortFacade() {
        DirectedGraph<String> buildGraph = GraphMathKit.<String>newDirectedGraph()
                .addDependency("gateway", "auth")
                .addDependency("gateway", "billing")
                .addDependency("auth", "common")
                .addDependency("billing", "common");

        TopologicalSortResult<String> result = GraphMathKit.topologicalSort(buildGraph);

        assertTrue(result.acyclic());
        assertEquals(List.of("common", "auth", "billing", "gateway"), result.order());
        assertEquals(List.of(
                List.of("common"),
                List.of("auth", "billing"),
                List.of("gateway")
        ), result.levels());
    }

    @Test
    void detectsCircularMicroserviceDependenciesViaTarjanSccFacade() {
        Map<String, List<String>> deps = Map.of(
                "order-svc", List.of("payment-svc", "inventory-svc"),
                "payment-svc", List.of("order-svc"),
                "inventory-svc", List.of("warehouse-svc"),
                "warehouse-svc", List.of()
        );

        List<Set<String>> sccs = GraphMathKit.findSccs(deps);
        List<Set<String>> cycles = GraphMathKit.findCyclicComponents(deps);

        assertEquals(3, sccs.size());
        assertEquals(List.of(Set.of("order-svc", "payment-svc")), cycles);
    }

    @Test
    void allocatesKubernetesPodsToNodesViaFfdBinPackingFacade() {
        List<PackItem<String>> pods = List.of(
                GraphMathKit.packItem("api-1", 4.0),
                GraphMathKit.packItem("ml-worker", 12.0),
                GraphMathKit.packItem("cache-1", 4.0),
                GraphMathKit.packItem("batch-1", 8.0),
                GraphMathKit.packItem("metrics", 4.0)
        );

        BinPackingResult<String> allocation = GraphMathKit.packBins(pods, 16.0);

        assertEquals(2, allocation.binCount());
        assertEquals(1.0, allocation.overallUtilization(), 1e-9);
        assertEquals(32.0, allocation.totalUsedCapacity(), 1e-9);
    }

    @Test
    void computesExactRevenueSplitWithoutRoundingDriftViaRationalFacade() {
        Rational shareA = GraphMathKit.parseRational("1/3");
        Rational shareB = GraphMathKit.rational(2, 6);
        Rational shareC = GraphMathKit.parseRational("2/6");

        Rational total = shareA.add(shareB).add(shareC);
        assertEquals(Rational.ONE, total);

        Rational fee = GraphMathKit.rational(100, 1).multiply(shareA);
        assertEquals(new BigDecimal("33.33"), fee.toBigDecimal(2, RoundingMode.HALF_UP));
    }

    @Test
    void combinesDependencyValidationBinPackingAndExactCostAllocationEndToEnd() {
        // 1. Validate build graph has no circular dependencies (Tarjan + Kahn)
        Map<String, List<String>> serviceGraph = Map.of(
                "db", List.of("auth", "catalog"),
                "auth", List.of("gateway"),
                "catalog", List.of("gateway"),
                "gateway", List.of()
        );
        assertTrue(GraphMathKit.findCyclicComponents(serviceGraph).isEmpty());

        DirectedGraph<String> dag = GraphMathKit.newDirectedGraph();
        serviceGraph.forEach((from, targets) -> {
            dag.addNode(from);
            targets.forEach(to -> dag.addEdge(from, to));
        });
        TopologicalSortResult<String> topo = GraphMathKit.topologicalSort(dag);
        assertTrue(topo.acyclic());
        assertEquals("db", topo.order().get(0));
        assertEquals("gateway", topo.order().get(topo.order().size() - 1));

        // 2. Pack services onto 8-vCPU hosts
        List<PackItem<String>> workloads = List.of(
                GraphMathKit.packItem("db", 6.0),
                GraphMathKit.packItem("auth", 2.0),
                GraphMathKit.packItem("catalog", 5.0),
                GraphMathKit.packItem("gateway", 3.0)
        );
        BinPackingResult<String> packed = GraphMathKit.packBins(workloads, 8.0);
        assertEquals(2, packed.binCount());

        // 3. Split total host cost ($300) proportionally by exact vCPU share (6/16, 2/16, 5/16, 3/16)
        Rational hostCost = GraphMathKit.rational(300, 1);
        Rational dbCost = hostCost.multiply(GraphMathKit.rational(6, 16));
        Rational authCost = hostCost.multiply(GraphMathKit.rational(2, 16));
        Rational catalogCost = hostCost.multiply(GraphMathKit.rational(5, 16));
        Rational gatewayCost = hostCost.multiply(GraphMathKit.rational(3, 16));

        assertEquals(hostCost, dbCost.add(authCost).add(catalogCost).add(gatewayCost));
        assertEquals("225/2", dbCost.toString());
    }

    @Test
    void routesWarehouseRobotAroundObstaclesViaAStarFacade() {
        Set<GridPoint> shelves = Set.of(new GridPoint(1, 0), new GridPoint(1, 1), new GridPoint(1, 2));
        AStarGraph<GridPoint> floor = GraphMathKit.aStarGrid(4, 4, shelves, false);

        AStarResult<GridPoint> route = GraphMathKit.aStarGridPath(
                floor, new GridPoint(0, 0), new GridPoint(3, 0), false).orElseThrow();

        assertEquals(9.0, route.totalCost(), 1e-9);
        assertEquals(new GridPoint(0, 0), route.path().get(0));
        assertEquals(new GridPoint(3, 0), route.path().get(route.path().size() - 1));
    }

    @Test
    void detectsFxArbitrageNegativeCycleViaBellmanFordFacade() {
        BellmanFordGraph<String> fx = GraphMathKit.<String>newBellmanFordGraph()
                .addDirectedEdge("USD", "EUR", -0.3)
                .addDirectedEdge("EUR", "KRW", -0.2)
                .addDirectedEdge("KRW", "USD", 0.1);

        BellmanFordResult<String> result = GraphMathKit.bellmanFord(fx, "USD");

        assertTrue(result.hasNegativeCycle());
        assertEquals(4, result.negativeCyclePath().size());
        assertEquals(result.negativeCyclePath().get(0), result.negativeCyclePath().get(3));
    }

    @Test
    void computesAllPairsRegionLatencyMatrixViaFloydWarshallFacade() {
        FloydWarshallGraph<String> mesh = GraphMathKit.<String>newFloydWarshallGraph()
                .addDirectedEdge("kr", "jp", 30.0)
                .addDirectedEdge("jp", "us", 90.0)
                .addDirectedEdge("kr", "us", 150.0)
                .addDirectedEdge("us", "eu", 80.0);

        FloydWarshallResult<String> result = GraphMathKit.floydWarshall(mesh);

        assertFalse(result.hasNegativeCycle());
        assertEquals(200.0, result.distance("kr", "eu").orElseThrow(), 1e-9);
        assertEquals(List.of("kr", "jp", "us", "eu"), result.shortestPath("kr", "eu").orElseThrow());
    }

    @Test
    void auditsNetworkSinglePointsOfFailureViaBridgeArticulationFacade() {
        UndirectedGraph<String> dcTopology = GraphMathKit.<String>newUndirectedGraph()
                .addEdge("az1-a", "az1-b")
                .addEdge("az1-b", "az1-gw")
                .addEdge("az1-gw", "az1-a")
                .addEdge("az1-gw", "az2-gw") // single WAN bridge
                .addEdge("az2-gw", "az2-a")
                .addEdge("az2-a", "az2-b")
                .addEdge("az2-b", "az2-gw");

        SpofAnalysisResult<String> spof = GraphMathKit.analyzeSpof(dcTopology);

        assertTrue(spof.hasSinglePointsOfFailure());
        assertEquals(Set.of("az1-gw", "az2-gw"), spof.articulationPoints());
        assertEquals(Set.of(new UndirectedEdge<>("az1-gw", "az2-gw")), spof.bridges());
    }

    @Test
    void buildsMinimumCostFiberBackboneViaKruskalAndPrimMstFacade() {
        MstGraph<String> sites = GraphMathKit.<String>newMstGraph()
                .addEdge("seoul", "busan", 4.0)
                .addEdge("seoul", "daejeon", 1.5)
                .addEdge("daejeon", "busan", 2.0)
                .addEdge("daejeon", "gwangju", 1.8)
                .addEdge("gwangju", "busan", 2.5);

        MstResult<String> kruskal = GraphMathKit.kruskalMst(sites);
        MstResult<String> prim = GraphMathKit.primMst(sites);

        assertTrue(kruskal.isConnected());
        assertTrue(prim.isConnected());
        assertEquals(3, kruskal.edges().size());
        assertEquals(5.3, kruskal.totalWeight(), 1e-9);
        assertEquals(kruskal.totalWeight(), prim.totalWeight(), 1e-9);
    }

    @Test
    void verifiesMstBackboneHasAllBridgesUntilRedundantLinkAddedEndToEnd() {
        MstGraph<String> candidates = GraphMathKit.<String>newMstGraph()
                .addEdge("A", "B", 1.0)
                .addEdge("B", "C", 2.0)
                .addEdge("C", "D", 3.0)
                .addEdge("A", "D", 10.0);

        MstResult<String> mst = GraphMathKit.kruskalMst(candidates);
        assertTrue(mst.isConnected());
        assertEquals(6.0, mst.totalWeight(), 1e-9);

        // Every edge in a tree is a bridge (3 bridges)
        UndirectedGraph<String> backbone = GraphMathKit.newUndirectedGraph();
        for (MstEdge<String> e : mst.edges()) {
            backbone.addEdge(e.u(), e.v());
        }
        assertEquals(3, GraphMathKit.analyzeSpof(backbone).bridges().size());

        // Adding closing link A--D turns the tree into a biconnected ring with 0 SPOFs
        backbone.addEdge("A", "D");
        assertFalse(GraphMathKit.analyzeSpof(backbone).hasSinglePointsOfFailure());
    }

    @Test
    void computesBandwidthBottleneckMaxFlowMinCutViaDinicFacade() {
        FlowNetwork<String> net = GraphMathKit.<String>newFlowNetwork()
                .addEdge("origin", "edge-a", 15.0)
                .addEdge("origin", "edge-b", 10.0)
                .addEdge("edge-a", "edge-b", 5.0)
                .addEdge("edge-a", "cdn", 8.0)
                .addEdge("edge-b", "cdn", 12.0);

        MaxFlowMinCutResult<String> result = GraphMathKit.maxFlowMinCut(net, "origin", "cdn");

        assertEquals(20.0, result.maxFlow(), 1e-9);
        assertEquals(20.0, result.cutCapacity(), 1e-9);
        assertTrue(result.sourceSide().contains("origin"));
        assertTrue(result.sinkSide().contains("cdn"));
    }

    @Test
    void optimizesMinimumCostLogisticsFlowViaMcmfFacade() {
        McmfNetwork<String> logistics = GraphMathKit.<String>newMcmfNetwork()
                .addEdge("SRC", "WH1", 10, 0)
                .addEdge("SRC", "WH2", 8, 0)
                .addEdge("WH1", "ST1", 10, 4)
                .addEdge("WH1", "ST2", 10, 6)
                .addEdge("WH2", "ST1", 8, 7)
                .addEdge("WH2", "ST2", 8, 2)
                .addEdge("ST1", "SNK", 9, 0)
                .addEdge("ST2", "SNK", 9, 0);

        McmfResult<String> full = GraphMathKit.minCostMaxFlow(logistics, "SRC", "SNK");
        assertEquals(18L, full.totalFlow());
        assertEquals(58L, full.totalCost());
        assertTrue(full.targetFlowReached());

        McmfResult<String> partial = GraphMathKit.minCostMaxFlow(logistics, "SRC", "SNK", 10L);
        assertEquals(10L, partial.totalFlow());
        // 8 via WH2->ST2 (16) + 2 via WH1->ST1 (8) = 24
        assertEquals(24L, partial.totalCost());
        assertTrue(partial.targetFlowReached());
    }

    @Test
    void solvesOptimalWorkerTaskAssignmentViaHungarianFacade() {
        double[][] costMatrix = {
                {9, 2, 7, 8},
                {6, 4, 3, 7},
                {5, 8, 1, 8},
                {7, 6, 9, 4}
        };

        HungarianResult minCost = GraphMathKit.hungarianMinimize(costMatrix);
        assertEquals(13.0, minCost.totalValue(), 1e-9);
        assertArrayEquals(new int[]{1, 0, 2, 3}, minCost.rowToCol());

        HungarianResult maxProfit = GraphMathKit.hungarianMaximize(new double[][]{
                {10, 19, 8},
                {15, 17, 12},
                {13, 18, 15}
        });
        assertEquals(49.0, maxProfit.totalValue(), 1e-9);
    }

    @Test
    void findsMaximumCardinalityMatchingAndKonigCoverViaHopcroftKarpFacade() {
        BipartiteGraph<String, String> graph = GraphMathKit.<String, String>newBipartiteGraph()
                .addEdge("dev-1", "task-a")
                .addEdge("dev-2", "task-a").addEdge("dev-2", "task-b")
                .addEdge("dev-3", "task-b").addEdge("dev-3", "task-c")
                .addEdge("dev-4", "task-a");

        BipartiteMatchingResult<String, String> result = GraphMathKit.hopcroftKarpMatching(graph);

        assertEquals(3, result.matchingSize());
        assertEquals(3, result.minimumVertexCover().size());
        assertEquals(
                result.minimumVertexCover(),
                GraphMathKit.konigMinimumVertexCover(graph, result.leftToRight())
        );
    }

    @Test
    void computesAndVerifiesStableMatchingViaGaleShapleyFacade() {
        Map<String, List<String>> candidates = new LinkedHashMap<>();
        candidates.put("Alice", List.of("TeamA", "TeamB", "TeamC"));
        candidates.put("Bob", List.of("TeamB", "TeamA", "TeamC"));
        candidates.put("Cara", List.of("TeamA", "TeamB", "TeamC"));

        Map<String, List<String>> teams = new LinkedHashMap<>();
        teams.put("TeamA", List.of("Bob", "Alice", "Cara"));
        teams.put("TeamB", List.of("Alice", "Bob", "Cara"));
        teams.put("TeamC", List.of("Alice", "Bob", "Cara"));

        StableMatchingResult<String, String> result = GraphMathKit.stableMatching(candidates, teams);

        assertEquals(3, result.matchedCount());
        assertEquals(Map.of("Alice", "TeamA", "Bob", "TeamB", "Cara", "TeamC"), result.proposerToAcceptor());
        assertTrue(GraphMathKit.isStableMatching(candidates, teams, result.proposerToAcceptor()));
    }

    @Test
    void batch4GraphAlgorithmsViaFacade() {
        var pr = GraphMathKit.pageRank(Map.of("A", List.of("B"), "B", List.of("A")), 0.85, 50);
        assertEquals(0.5, pr.get("A"), 1e-4);

        var louvain = GraphMathKit.newLouvainDetector().addEdge("a", "b", 1.0).detect(10);
        assertEquals(1, louvain.communityCount());

        var bc = GraphMathKit.betweennessCentrality(Map.of("A", List.of("B"), "B", List.of("C")), true, true);
        assertEquals(1.0, bc.get("B"), 1e-9);

        var lca = GraphMathKit.newBinaryLiftingLca(3, 0, List.of(new int[]{0, 1}, new int[]{0, 2}));
        assertEquals(0, lca.lca(1, 2));

        var cpm = GraphMathKit.solveCriticalPath(List.of(
                new com.msp.graph.cpm.CriticalPathMethodSolver.TaskSpec("T1", 3, List.of()),
                new com.msp.graph.cpm.CriticalPathMethodSolver.TaskSpec("T2", 4, List.of("T1"))));
        assertEquals(7L, cpm.makespan());
    }

    @Test
    void batch5GraphOptimizationViaFacade() {
        double[][] sq = {{0, 1, 2, 1}, {1, 0, 1, 2}, {2, 1, 0, 1}, {1, 2, 1, 0}};
        assertEquals(4.0, GraphMathKit.solveTsp2Opt(sq).totalDistance(), 1e-9);

        var ks = GraphMathKit.solveKnapsack01(List.of(
                new com.msp.graph.knapsack.Knapsack01Solver.Item("A", 2, 10),
                new com.msp.graph.knapsack.Knapsack01Solver.Item("B", 3, 25)), 4);
        assertEquals(25L, ks.maxValue());

        var iv = GraphMathKit.optimizeIntervals(List.of(
                new com.msp.graph.intervalsched.WeightedIntervalScheduler.Job("j1", 0, 2, 10),
                new com.msp.graph.intervalsched.WeightedIntervalScheduler.Job("j2", 2, 4, 20)));
        assertEquals(30.0, iv.totalWeight(), 1e-9);

        var lp = GraphMathKit.maximizeLp(new double[]{3, 2}, new double[][]{{1, 1}, {1, 0}}, new double[]{4, 2});
        assertEquals(10.0, lp.optimalValue(), 1e-6);

        var rng = new java.util.Random(1L);
        var sa = GraphMathKit.simulatedAnnealingMinimize(5.0, x -> x * x, x -> x * 0.5, 5.0, 0.9, 30, rng);
        assertTrue(sa.bestEnergy() < 1.0);
    }

    @Test
    void batch6GraphAndMathViaFacade() {
        var rng = new java.util.Random(7L);
        var ga = GraphMathKit.geneticMaximize(6, 5, 0.1, 1, () -> 10, x -> x, (a, b) -> a, x -> x, rng);
        assertEquals(10.0, ga.bestFitness(), 1e-9);

        var csp = GraphMathKit.<String, Integer>newCspSolver()
                .addVariable("A", List.of(1, 2)).addVariable("B", List.of(1, 2))
                .addAllDifferent(List.of("A", "B")).solve().orElseThrow();
        assertNotEquals(csp.get("A"), csp.get("B"));

        assertTrue(GraphMathKit.newGraphExporter(true).addEdge("a", "b", "go").toMermaidFlowchart("LR").contains("a -->|\"go\"| b"));

        var csr = GraphMathKit.sparseMatrixFromDense(new double[][]{{2, 0}, {0, 3}});
        assertArrayEquals(new double[]{4.0, 9.0}, csr.multiplyVector(new double[]{2.0, 3.0}), 1e-9);

        assertArrayEquals(new double[]{2.0, 1.0}, GraphMathKit.solveLinearSystemLu(
                new double[][]{{1, 1}, {2, -1}}, new double[]{3, 3}), 1e-9);
        assertEquals(2.0, GraphMathKit.choleskyDecompose(new double[][]{{4, 0}, {0, 9}})[0][0], 1e-9);
    }

    @Test
    void batch7GraphAndMathViaFacade() {
        var qr = GraphMathKit.qrDecompose(new double[][]{{1, 2}, {0, 3}});
        assertEquals(3.0, Math.abs(qr.r()[1][1]), 1e-6);

        var svd = GraphMathKit.svdLowRank(new double[][]{{2, 4}, {1, 2}}, 1, 50);
        assertEquals(4.0, svd.reconstruct()[0][1], 1e-3);

        var spec = GraphMathKit.fft1d(new double[]{1, 0, -1, 0});
        assertEquals(4, spec.length);

        assertEquals(2.0, GraphMathKit.polynomial(1, 0, -4).findRoot(3.0, 1e-9, 30), 1e-6);
        assertEquals(3.0, GraphMathKit.fitCubicSpline(new double[]{0, 1, 2}, new double[]{1, 3, 5}).interpolate(1.0), 1e-9);
    }

    @Test
    void batch8NumericalAnd3dMathViaFacade() {
        assertEquals(2.0, GraphMathKit.integrateSimpson(Math::sin, 0.0, Math.PI, 40), 1e-6);
        assertEquals(Math.E, GraphMathKit.solveOdeRk4((t, y) -> y, 0.0, 1.0, 1.0, 50), 1e-7);
        assertTrue(GraphMathKit.bigDecimalExp(java.math.BigDecimal.ONE, new java.math.MathContext(12))
                .toPlainString().startsWith("2.718281828"));
        assertEquals(5.0, GraphMathKit.complex(3, 4).abs(), 1e-12);
        var q = GraphMathKit.quaternionFromAxisAngle(0, 0, 1, Math.PI / 2.0);
        assertArrayEquals(new double[]{0.0, 1.0, 0.0}, q.rotateVector(1, 0, 0), 1e-12);
    }

    @Test
    void batch9GeometryAndPrimesViaFacade() {
        var hull = GraphMathKit.convexHull2d(List.of(
                new com.msp.math.convexhull.ConvexHullAndrew2D.Point2D(0, 0),
                new com.msp.math.convexhull.ConvexHullAndrew2D.Point2D(4, 0),
                new com.msp.math.convexhull.ConvexHullAndrew2D.Point2D(2, 2),
                new com.msp.math.convexhull.ConvexHullAndrew2D.Point2D(4, 4),
                new com.msp.math.convexhull.ConvexHullAndrew2D.Point2D(0, 4)));
        assertEquals(4, hull.size());

        assertEquals(10.0, GraphMathKit.polygonArea(List.of(
                new com.msp.math.polygon2d.PolygonAreaCentroid.Point2D(0, 0),
                new com.msp.math.polygon2d.PolygonAreaCentroid.Point2D(5, 0),
                new com.msp.math.polygon2d.PolygonAreaCentroid.Point2D(5, 2),
                new com.msp.math.polygon2d.PolygonAreaCentroid.Point2D(0, 2))), 1e-9);

        var inter = GraphMathKit.segmentIntersection(
                new com.msp.math.seginter.LineSegmentIntersection.Segment2D(
                        new com.msp.math.seginter.LineSegmentIntersection.Point2D(0, 0),
                        new com.msp.math.seginter.LineSegmentIntersection.Point2D(2, 2)),
                new com.msp.math.seginter.LineSegmentIntersection.Segment2D(
                        new com.msp.math.seginter.LineSegmentIntersection.Point2D(0, 2),
                        new com.msp.math.seginter.LineSegmentIntersection.Point2D(2, 0)));
        assertEquals(1.0, inter.orElseThrow().x(), 1e-9);

        var vor = GraphMathKit.newVoronoi2d(List.of(
                new com.msp.math.voronoi2d.VoronoiNearestRegion2D.Site("A", 0, 0),
                new com.msp.math.voronoi2d.VoronoiNearestRegion2D.Site("B", 10, 0)));
        assertEquals("A", vor.nearestSite(1, 0).id());

        assertTrue(GraphMathKit.isPrime64(2_147_483_647L));
        assertEquals(4, GraphMathKit.sievePrimesUpTo(10).size());
    }

    @Test
    void batch10MathSkillsViaFacade() {
        assertEquals(252L, GraphMathKit.newModularCombinatorics(20, 1_000_000_007L).nCr(10, 5));
        assertEquals(java.math.BigInteger.valueOf(23), GraphMathKit.solveCrt(new long[]{2, 3, 2}, new long[]{3, 5, 7}).value());
        assertEquals(5, GraphMathKit.smoothSavitzkyGolay5(new double[]{1, 1, 1, 1, 1}).length);
        assertEquals(0.0, GraphMathKit.dtwDistance(new double[]{1, 2}, new double[]{1, 1, 2}), 1e-9);
        var f = GraphMathKit.siQuantity(2, com.msp.math.dimunit.UnitDimensionalAnalyzer.Dimension.MASS)
                .multiply(GraphMathKit.siQuantity(3, com.msp.math.dimunit.UnitDimensionalAnalyzer.Dimension.ACCELERATION));
        assertEquals(com.msp.math.dimunit.UnitDimensionalAnalyzer.Dimension.FORCE, f.dimension());
    }
}
