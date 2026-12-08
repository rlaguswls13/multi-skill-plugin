package com.msp.starter.graphmath;

import com.msp.graph.binpack.BinPackingResult;
import com.msp.graph.binpack.PackItem;
import com.msp.graph.dijkstra.PathResult;
import com.msp.graph.dijkstra.WeightedGraph;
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
}
