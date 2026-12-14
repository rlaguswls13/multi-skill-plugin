package com.msp.graph.knapsack;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Knapsack01SolverTest {

    @Test
    void findsOptimalValueAndReconstructsSelectedItems() {
        var items = List.of(
                new Knapsack01Solver.Item("A", 1, 10),
                new Knapsack01Solver.Item("B", 3, 40),
                new Knapsack01Solver.Item("C", 4, 50),
                new Knapsack01Solver.Item("D", 5, 70)
        );
        var sol = Knapsack01Solver.solve(items, 8);
        assertEquals(110L, sol.maxValue()); // B(3,40) + D(5,70)
        assertEquals(8, sol.totalWeight());
        assertEquals(2, sol.selectedItems().size());
    }

    @Test
    void handlesZeroCapacityAndEmptyList() {
        var sol = Knapsack01Solver.solve(List.of(new Knapsack01Solver.Item("A", 2, 10)), 0);
        assertEquals(0L, sol.maxValue());
        assertTrue(sol.selectedItems().isEmpty());
    }

    @Test
    void rejectsNegativeCapacity() {
        assertThrows(IllegalArgumentException.class, () -> Knapsack01Solver.solve(List.of(), -1));
    }
}
