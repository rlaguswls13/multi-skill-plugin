package com.msp.graph.mst;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MinimumSpanningTreeSolverTest {

    @Test
    void kruskalAndPrimProduceIdenticalOptimalMstWeightOnConnectedGraph() {
        MstGraph<String> grid = new MstGraph<String>()
                .addEdge("DC-A", "DC-B", 4.0)
                .addEdge("DC-A", "DC-C", 2.0)
                .addEdge("DC-B", "DC-C", 1.0)
                .addEdge("DC-B", "DC-D", 5.0)
                .addEdge("DC-C", "DC-D", 8.0)
                .addEdge("DC-C", "DC-E", 10.0)
                .addEdge("DC-D", "DC-E", 2.0);

        MstResult<String> kruskal = MinimumSpanningTreeSolver.kruskal(grid);
        MstResult<String> prim = MinimumSpanningTreeSolver.prim(grid);

        assertTrue(kruskal.isConnected());
        assertTrue(prim.isConnected());
        assertEquals(4, kruskal.edges().size());
        assertEquals(4, prim.edges().size());
        // Optimal MST: (A-C:2) + (B-C:1) + (B-D:5) + (D-E:2) = 10.0
        assertEquals(10.0, kruskal.totalWeight(), 1e-9);
        assertEquals(10.0, prim.totalWeight(), 1e-9);
    }

    @Test
    void returnsMinimumSpanningForestAndDisconnectedFlagForDisconnectedGraph() {
        MstGraph<String> graph = new MstGraph<String>()
                .addEdge("A", "B", 3.0)
                .addEdge("B", "C", 1.0)
                .addEdge("A", "C", 5.0)
                .addEdge("X", "Y", 2.5)
                .addNode("ISOLATED");

        MstResult<String> kruskal = MinimumSpanningTreeSolver.kruskal(graph);
        MstResult<String> prim = MinimumSpanningTreeSolver.prim(graph);

        assertFalse(kruskal.isConnected());
        assertFalse(prim.isConnected());
        assertEquals(3, kruskal.edges().size());
        assertEquals(3, prim.edges().size());
        assertEquals(6.5, kruskal.totalWeight(), 1e-9);
        assertEquals(6.5, prim.totalWeight(), 1e-9);
    }

    @Test
    void supportsNegativeAndZeroEdgeWeights() {
        MstGraph<String> graph = new MstGraph<String>()
                .addEdge("A", "B", -4.0)
                .addEdge("B", "C", 0.0)
                .addEdge("A", "C", 2.0);

        MstResult<String> kruskal = MinimumSpanningTreeSolver.kruskal(graph);
        MstResult<String> prim = MinimumSpanningTreeSolver.prim(graph);

        assertTrue(kruskal.isConnected());
        assertTrue(prim.isConnected());
        assertEquals(-4.0, kruskal.totalWeight(), 1e-9);
        assertEquals(-4.0, prim.totalWeight(), 1e-9);
    }

    @Test
    void handlesParallelEdgesAndIgnoresSelfLoops() {
        MstGraph<String> graph = new MstGraph<String>()
                .addEdge("A", "A", -10.0) // self-loop must be ignored
                .addEdge("A", "B", 9.0)
                .addEdge("A", "B", 1.5)   // lighter parallel edge
                .addEdge("B", "C", 3.5);

        MstResult<String> kruskal = MinimumSpanningTreeSolver.kruskal(graph);
        MstResult<String> prim = MinimumSpanningTreeSolver.prim(graph);

        assertEquals(2, kruskal.edges().size());
        assertEquals(2, prim.edges().size());
        assertEquals(5.0, kruskal.totalWeight(), 1e-9);
        assertEquals(5.0, prim.totalWeight(), 1e-9);
    }

    @Test
    void handlesEmptyAndSingleNodeGraphs() {
        MstResult<String> emptyK = MinimumSpanningTreeSolver.kruskal(new MstGraph<>());
        MstResult<String> emptyP = MinimumSpanningTreeSolver.prim(new MstGraph<>());
        assertTrue(emptyK.isConnected());
        assertTrue(emptyP.isConnected());
        assertEquals(0.0, emptyK.totalWeight(), 1e-9);
        assertTrue(emptyK.edges().isEmpty());

        MstGraph<String> single = new MstGraph<String>().addNode("ONLY");
        MstResult<String> singleK = MinimumSpanningTreeSolver.kruskal(single);
        MstResult<String> singleP = MinimumSpanningTreeSolver.prim(single);
        assertTrue(singleK.isConnected());
        assertTrue(singleP.isConnected());
        assertTrue(singleK.edges().isEmpty());
        assertTrue(singleP.edges().isEmpty());
    }

    @Test
    void rejectsNullGraphAndNonFiniteWeights() {
        MstGraph<String> g = new MstGraph<>();
        assertThrows(IllegalArgumentException.class, () -> g.addEdge("A", "B", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> g.addEdge("A", "B", Double.POSITIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> g.addEdge(null, "B", 1.0));
        assertThrows(NullPointerException.class, () -> MinimumSpanningTreeSolver.kruskal(null));
        assertThrows(NullPointerException.class, () -> MinimumSpanningTreeSolver.prim(null));
    }
}
