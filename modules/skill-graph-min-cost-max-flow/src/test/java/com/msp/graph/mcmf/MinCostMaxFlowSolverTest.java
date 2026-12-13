package com.msp.graph.mcmf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MinCostMaxFlowSolverTest {

    @Test
    void optimizesLogisticsTransportationSupplyAndDemand() {
        // 2 warehouses (W1 supply 10, W2 supply 8) -> 2 stores (S1 demand 9, S2 demand 9)
        McmfNetwork<String> net = new McmfNetwork<String>()
                .addEdge("SRC", "W1", 10, 0)
                .addEdge("SRC", "W2", 8, 0)
                .addEdge("W1", "S1", 10, 4)
                .addEdge("W1", "S2", 10, 6)
                .addEdge("W2", "S1", 8, 7)
                .addEdge("W2", "S2", 8, 2)
                .addEdge("S1", "SNK", 9, 0)
                .addEdge("S2", "SNK", 9, 0);

        McmfResult<String> result = MinCostMaxFlowSolver.solve(net, "SRC", "SNK");

        // Optimal: W1->S1 (9 @ 4 = 36), W1->S2 (1 @ 6 = 6), W2->S2 (8 @ 2 = 16) => flow=18, cost=58
        assertEquals(18L, result.totalFlow());
        assertEquals(58L, result.totalCost());
        assertTrue(result.targetFlowReached());
        assertEquals(58L, result.edgeAllocations().stream().mapToLong(McmfEdge::totalCost).sum());
    }

    @Test
    void respectsOptionalTargetFlowLimitAndPicksCheapestRoutesFirst() {
        McmfNetwork<String> net = new McmfNetwork<String>()
                .addEdge("S", "A", 5, 2)
                .addEdge("A", "T", 5, 3)   // path cost 5 per unit, cap 5
                .addEdge("S", "B", 10, 1)
                .addEdge("B", "T", 10, 1)  // path cost 2 per unit, cap 10
                .addEdge("S", "T", 4, 10); // path cost 10 per unit, cap 4

        McmfResult<String> limited = MinCostMaxFlowSolver.solve(net, "S", "T", 12L);
        // 10 units via B (cost 20) + 2 units via A (cost 10) = 30
        assertEquals(12L, limited.totalFlow());
        assertEquals(30L, limited.totalCost());
        assertTrue(limited.targetFlowReached());

        McmfResult<String> exceeded = MinCostMaxFlowSolver.solve(net, "S", "T", 50L);
        assertEquals(19L, exceeded.totalFlow());
        assertEquals(10 * 2 + 5 * 5 + 4 * 10, exceeded.totalCost());
        assertFalse(exceeded.targetFlowReached());
    }

    @Test
    void handlesNegativeUnitCostsViaSpfaPotentialInitialization() {
        // Negative costs represent rebates/subsidies (acyclic)
        McmfNetwork<String> net = new McmfNetwork<String>()
                .addEdge("S", "A", 4, -5)
                .addEdge("A", "T", 4, 2)   // net -3 per unit
                .addEdge("S", "B", 6, 1)
                .addEdge("B", "T", 6, 1);  // net +2 per unit

        McmfResult<String> result = MinCostMaxFlowSolver.solve(net, "S", "T", 7L);
        // 4 units via A (-12) + 3 units via B (+6) = -6
        assertEquals(7L, result.totalFlow());
        assertEquals(-6L, result.totalCost());
        assertTrue(result.targetFlowReached());
    }

    @Test
    void returnsZeroFlowWhenDisconnectedOrZeroLimit() {
        McmfNetwork<String> net = new McmfNetwork<String>()
                .addEdge("S", "A", 5, 1)
                .addEdge("B", "T", 5, 1);

        McmfResult<String> disconnected = MinCostMaxFlowSolver.solve(net, "S", "T", 3L);
        assertEquals(0L, disconnected.totalFlow());
        assertEquals(0L, disconnected.totalCost());
        assertFalse(disconnected.targetFlowReached());

        McmfResult<String> zeroLimit = MinCostMaxFlowSolver.solve(net, "S", "T", 0L);
        assertEquals(0L, zeroLimit.totalFlow());
        assertEquals(0L, zeroLimit.totalCost());
        assertTrue(zeroLimit.targetFlowReached());
    }

    @Test
    void detectsReachableNegativeCostCycle() {
        McmfNetwork<String> net = new McmfNetwork<String>()
                .addEdge("S", "A", 5, 0)
                .addEdge("A", "B", 5, -3)
                .addEdge("B", "A", 5, 1)
                .addEdge("B", "T", 5, 0);

        assertThrows(IllegalStateException.class, () -> MinCostMaxFlowSolver.solve(net, "S", "T"));
    }

    @Test
    void rejectsInvalidInputs() {
        McmfNetwork<String> net = new McmfNetwork<String>().addEdge("S", "T", 5, 1);

        assertThrows(IllegalArgumentException.class, () -> net.addEdge("A", "B", -1, 1));
        assertThrows(IllegalArgumentException.class, () -> MinCostMaxFlowSolver.solve(null, "S", "T"));
        assertThrows(IllegalArgumentException.class, () -> MinCostMaxFlowSolver.solve(net, "S", "S"));
        assertThrows(IllegalArgumentException.class, () -> MinCostMaxFlowSolver.solve(net, "S", "T", -5));
        assertThrows(IllegalArgumentException.class, () -> MinCostMaxFlowSolver.solve(net, "MISSING", "T"));
    }
}
