package com.msp.graph.spof;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BridgeArticulationAnalyzerTest {

    @Test
    void findsBridgeAndArticulationPointsConnectingTwoClusters() {
        // Cluster 1: A-B-C-A, Cluster 2: D-E-F-D, single bridge C--D
        UndirectedGraph<String> network = new UndirectedGraph<String>()
                .addEdge("A", "B")
                .addEdge("B", "C")
                .addEdge("C", "A")
                .addEdge("C", "D")
                .addEdge("D", "E")
                .addEdge("E", "F")
                .addEdge("F", "D");

        SpofAnalysisResult<String> result = BridgeArticulationAnalyzer.analyze(network);

        assertTrue(result.hasSinglePointsOfFailure());
        assertEquals(1, result.connectedComponents());
        assertEquals(Set.of("C", "D"), result.articulationPoints());
        assertEquals(Set.of(new UndirectedEdge<>("C", "D")), result.bridges());
    }

    @Test
    void identifiesHubAsArticulationPointAndAllSpokesAsBridgesInStarTopology() {
        UndirectedGraph<String> star = new UndirectedGraph<String>()
                .addEdge("HUB", "N1")
                .addEdge("HUB", "N2")
                .addEdge("HUB", "N3")
                .addEdge("HUB", "N4");

        SpofAnalysisResult<String> result = BridgeArticulationAnalyzer.analyze(star);

        assertEquals(Set.of("HUB"), result.articulationPoints());
        assertEquals(4, result.bridges().size());
        assertTrue(result.bridges().contains(new UndirectedEdge<>("N2", "HUB")));
    }

    @Test
    void reportsNoSpofsInBiconnectedRingTopology() {
        UndirectedGraph<String> ring = new UndirectedGraph<String>()
                .addEdge("R1", "R2")
                .addEdge("R2", "R3")
                .addEdge("R3", "R4")
                .addEdge("R4", "R1");

        SpofAnalysisResult<String> result = BridgeArticulationAnalyzer.analyze(ring);

        assertFalse(result.hasSinglePointsOfFailure());
        assertTrue(result.articulationPoints().isEmpty());
        assertTrue(result.bridges().isEmpty());
        assertEquals(1, result.connectedComponents());
    }

    @Test
    void treatsParallelRedundantLinksAsNonBridge() {
        UndirectedGraph<String> redundant = new UndirectedGraph<String>()
                .addEdge("DC-1", "DC-2")
                .addEdge("DC-1", "DC-2"); // dual fiber link

        SpofAnalysisResult<String> result = BridgeArticulationAnalyzer.analyze(redundant);

        assertFalse(result.hasSinglePointsOfFailure());
        assertTrue(result.bridges().isEmpty());
        assertTrue(result.articulationPoints().isEmpty());
    }

    @Test
    void analyzesMultipleDisconnectedComponentsAccurately() {
        UndirectedGraph<String> graph = new UndirectedGraph<String>()
                // Component 1: chain X-Y-Z
                .addEdge("X", "Y")
                .addEdge("Y", "Z")
                // Component 2: triangle T1-T2-T3-T1
                .addEdge("T1", "T2")
                .addEdge("T2", "T3")
                .addEdge("T3", "T1")
                // Component 3: isolated node
                .addNode("SOLO");

        SpofAnalysisResult<String> result = BridgeArticulationAnalyzer.analyze(graph);

        assertEquals(3, result.connectedComponents());
        assertEquals(Set.of("Y"), result.articulationPoints());
        assertEquals(
                Set.of(new UndirectedEdge<>("X", "Y"), new UndirectedEdge<>("Y", "Z")),
                result.bridges());
    }

    @Test
    void handlesDeepChainIterativelyWithoutStackOverflowAndValidatesInputs() {
        UndirectedGraph<Integer> chain = new UndirectedGraph<>();
        int length = 5_000;
        for (int i = 0; i < length - 1; i++) {
            chain.addEdge(i, i + 1);
        }

        SpofAnalysisResult<Integer> result = BridgeArticulationAnalyzer.analyze(chain);

        assertEquals(1, result.connectedComponents());
        assertEquals(length - 2, result.articulationPoints().size());
        assertEquals(length - 1, result.bridges().size());

        SpofAnalysisResult<String> empty = BridgeArticulationAnalyzer.analyze(new UndirectedGraph<>());
        assertEquals(0, empty.connectedComponents());
        assertFalse(empty.hasSinglePointsOfFailure());
        assertThrows(NullPointerException.class, () -> BridgeArticulationAnalyzer.analyze(null));
    }
}
