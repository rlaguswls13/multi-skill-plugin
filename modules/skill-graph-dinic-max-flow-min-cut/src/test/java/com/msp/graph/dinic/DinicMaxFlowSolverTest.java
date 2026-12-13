package com.msp.graph.dinic;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DinicMaxFlowSolverTest {

    @Test
    void computesClassicClrsMaxFlowAndMinCut() {
        FlowNetwork<String> network = new FlowNetwork<String>()
                .addEdge("S", "v1", 16)
                .addEdge("S", "v2", 13)
                .addEdge("v1", "v2", 10)
                .addEdge("v2", "v1", 4)
                .addEdge("v1", "v3", 12)
                .addEdge("v3", "v2", 9)
                .addEdge("v2", "v4", 14)
                .addEdge("v4", "v3", 7)
                .addEdge("v3", "T", 20)
                .addEdge("v4", "T", 4);

        MaxFlowMinCutResult<String> result = DinicMaxFlowSolver.solve(network, "S", "T");

        assertEquals(23.0, result.maxFlow(), 1e-9);
        assertEquals(23.0, result.cutCapacity(), 1e-9);
        assertEquals(Set.of("S", "v1", "v2", "v4"), result.sourceSide());
        assertEquals(Set.of("v3", "T"), result.sinkSide());
        assertEquals(3, result.minCutEdges().size());

        // Verify flow conservation at every intermediate vertex
        Map<String, Double> net = new LinkedHashMap<>();
        for (FlowEdge<String> e : result.edgeFlows()) {
            assertTrue(e.flow() >= 0.0 && e.flow() <= e.capacity() + 1e-9);
            net.merge(e.from(), -e.flow(), Double::sum);
            net.merge(e.to(), e.flow(), Double::sum);
        }
        assertEquals(-23.0, net.get("S"), 1e-9);
        assertEquals(23.0, net.get("T"), 1e-9);
        for (String mid : Set.of("v1", "v2", "v3", "v4")) {
            assertEquals(0.0, net.getOrDefault(mid, 0.0), 1e-9);
        }
    }

    @Test
    void supportsParallelEdgesAndIdentifiesBottleneckCut() {
        FlowNetwork<String> network = new FlowNetwork<String>()
                .addEdge("S", "A", 10.5)
                .addEdge("S", "A", 4.5)
                .addEdge("A", "B", 6.0)
                .addEdge("A", "B", 3.5)
                .addEdge("B", "T", 20.0);

        MaxFlowMinCutResult<String> result = DinicMaxFlowSolver.solve(network, "S", "T");

        assertEquals(9.5, result.maxFlow(), 1e-9);
        assertEquals(9.5, result.cutCapacity(), 1e-9);
        assertEquals(Set.of("S", "A"), result.sourceSide());
        assertEquals(Set.of("B", "T"), result.sinkSide());
        assertEquals(2, result.minCutEdges().size());
        assertTrue(result.minCutEdges().stream().allMatch(e -> e.from().equals("A") && e.to().equals("B")));
    }

    @Test
    void returnsZeroFlowForDisconnectedSourceAndSink() {
        FlowNetwork<String> network = new FlowNetwork<String>()
                .addEdge("S", "A", 10)
                .addEdge("B", "T", 10);

        MaxFlowMinCutResult<String> result = DinicMaxFlowSolver.solve(network, "S", "T");

        assertEquals(0.0, result.maxFlow(), 1e-9);
        assertEquals(0.0, result.cutCapacity(), 1e-9);
        assertEquals(Set.of("S", "A"), result.sourceSide());
        assertEquals(Set.of("B", "T"), result.sinkSide());
        assertTrue(result.minCutEdges().isEmpty());
    }

    @Test
    void handlesUndirectedEdgesAndDiamondNetwork() {
        FlowNetwork<Integer> network = new FlowNetwork<Integer>()
                .addUndirectedEdge(0, 1, 5)
                .addUndirectedEdge(0, 2, 5)
                .addUndirectedEdge(1, 2, 2)
                .addUndirectedEdge(1, 3, 4)
                .addUndirectedEdge(2, 3, 6);

        MaxFlowMinCutResult<Integer> result = DinicMaxFlowSolver.solve(network, 0, 3);

        assertEquals(10.0, result.maxFlow(), 1e-9);
        assertEquals(10.0, result.cutCapacity(), 1e-9);
    }

    @Test
    void solvesMultiLayerGridNetworkMaintainingMaxFlowMinCutEquality() {
        FlowNetwork<String> net = new FlowNetwork<>();
        int layers = 6;
        int width = 4;
        for (int w = 0; w < width; w++) {
            net.addEdge("S", "0_" + w, 10 + w);
            net.addEdge((layers - 1) + "_" + w, "T", 8 + w);
        }
        for (int l = 0; l < layers - 1; l++) {
            for (int w = 0; w < width; w++) {
                net.addEdge(l + "_" + w, (l + 1) + "_" + w, 5 + (l + w) % 4);
                if (w + 1 < width) {
                    net.addEdge(l + "_" + w, (l + 1) + "_" + (w + 1), 3);
                }
            }
        }

        MaxFlowMinCutResult<String> result = DinicMaxFlowSolver.solve(net, "S", "T");

        assertTrue(result.maxFlow() > 0.0);
        assertEquals(result.maxFlow(), result.cutCapacity(), 1e-9);
        assertTrue(result.sourceSide().contains("S"));
        assertTrue(result.sinkSide().contains("T"));
        assertEquals(net.nodes().size(), result.sourceSide().size() + result.sinkSide().size());
    }

    @Test
    void rejectsInvalidInputs() {
        FlowNetwork<String> net = new FlowNetwork<String>().addEdge("S", "T", 5.0);

        assertThrows(IllegalArgumentException.class, () -> net.addEdge("A", "B", -1.0));
        assertThrows(IllegalArgumentException.class, () -> net.addEdge("A", "B", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> net.addEdge("A", "B", Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> DinicMaxFlowSolver.solve(null, "S", "T"));
        assertThrows(IllegalArgumentException.class, () -> DinicMaxFlowSolver.solve(net, "S", "S"));
        assertThrows(IllegalArgumentException.class, () -> DinicMaxFlowSolver.solve(net, "S", "UNKNOWN"));
    }
}
