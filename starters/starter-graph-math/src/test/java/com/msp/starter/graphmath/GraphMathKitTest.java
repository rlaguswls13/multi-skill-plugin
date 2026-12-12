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
import com.msp.graph.floydwarshall.FloydWarshallGraph;
import com.msp.graph.floydwarshall.FloydWarshallResult;
import com.msp.graph.mst.MstEdge;
import com.msp.graph.mst.MstGraph;
import com.msp.graph.mst.MstResult;
import com.msp.graph.spof.SpofAnalysisResult;
import com.msp.graph.spof.UndirectedEdge;
import com.msp.graph.spof.UndirectedGraph;
import com.msp.graph.toposort.DirectedGraph;
import com.msp.graph.toposort.TopologicalSortResult;
import com.msp.math.rational.Rational;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
}
