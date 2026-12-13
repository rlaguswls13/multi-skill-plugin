package com.msp.graph.hungarian;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HungarianAlgorithmTest {

    @Test
    void minimizesClassicSquareCostMatrix() {
        double[][] costs = {
                {9, 2, 7, 8},
                {6, 4, 3, 7},
                {5, 8, 1, 8},
                {7, 6, 9, 4}
        };

        HungarianResult result = HungarianAlgorithm.minimize(costs);

        // Optimal: (0->1:2), (1->0:6), (2->2:1), (3->3:4) => total = 13
        assertEquals(HungarianMode.MINIMIZE, result.mode());
        assertEquals(13.0, result.totalValue(), 1e-9);
        assertArrayEquals(new int[]{1, 0, 2, 3}, result.rowToCol());
        assertArrayEquals(new int[]{1, 0, 2, 3}, result.colToRow());
        assertEquals(4, result.assignments().size());
    }

    @Test
    void maximizesSquareProfitMatrix() {
        double[][] profits = {
                {10, 19, 8},
                {15, 17, 12},
                {13, 18, 15}
        };

        HungarianResult result = HungarianAlgorithm.maximize(profits);

        // Optimal: (0->1:19), (1->0:15), (2->2:15) => total = 49
        assertEquals(HungarianMode.MAXIMIZE, result.mode());
        assertEquals(49.0, result.totalValue(), 1e-9);
        assertArrayEquals(new int[]{1, 0, 2}, result.rowToCol());
    }

    @Test
    void handlesRectangularMatrixWithMoreColumnsThanRows() {
        double[][] costs = {
                {10, 5, 13, 15},
                {3, 9, 18, 13},
                {10, 7, 2, 2}
        };

        HungarianResult result = HungarianAlgorithm.minimize(costs);

        // Optimal: (0->1:5), (1->0:3), (2->2 or 3:2) => total = 10
        assertEquals(10.0, result.totalValue(), 1e-9);
        assertEquals(3, result.assignments().size());
        assertEquals(3, result.rowToCol().length);
        assertEquals(4, result.colToRow().length);
        for (int c : result.rowToCol()) {
            assertTrue(c >= 0 && c < 4);
        }
    }

    @Test
    void handlesRectangularMatrixWithMoreRowsThanColumns() {
        double[][] profits = {
                {4, 1},
                {2, 9},
                {8, 7},
                {3, 5}
        };

        HungarianResult result = HungarianAlgorithm.maximize(profits);

        // Optimal: row 1 -> col 1 (9), row 2 -> col 0 (8) => total = 17; rows 0 & 3 unassigned (-1)
        assertEquals(17.0, result.totalValue(), 1e-9);
        assertEquals(2, result.assignments().size());
        assertArrayEquals(new int[]{-1, 1, 0, -1}, result.rowToCol());
        assertArrayEquals(new int[]{2, 1}, result.colToRow());
    }

    @Test
    void handlesNegativeWeightsAccurately() {
        double[][] costs = {
                {-5, -2, -1},
                {-3, -8, -4},
                {-6, -2, -7}
        };

        HungarianResult minRes = HungarianAlgorithm.minimize(costs);
        // Optimal min: (0->0:-5), (1->1:-8), (2->2:-7) => -20
        assertEquals(-20.0, minRes.totalValue(), 1e-9);
        assertArrayEquals(new int[]{0, 1, 2}, minRes.rowToCol());
    }

    @Test
    void rejectsInvalidMatricesAndModes() {
        assertThrows(IllegalArgumentException.class, () -> HungarianAlgorithm.minimize(null));
        assertThrows(IllegalArgumentException.class, () -> HungarianAlgorithm.minimize(new double[0][0]));
        assertThrows(IllegalArgumentException.class, () -> HungarianAlgorithm.minimize(new double[][]{{1, 2}, {3}}));
        assertThrows(IllegalArgumentException.class, () -> HungarianAlgorithm.minimize(new double[][]{{Double.NaN}}));
        assertThrows(IllegalArgumentException.class, () -> HungarianAlgorithm.minimize(new double[][]{{Double.POSITIVE_INFINITY}}));
        assertThrows(IllegalArgumentException.class, () -> HungarianAlgorithm.solve(new double[][]{{1.0}}, null));
    }
}
