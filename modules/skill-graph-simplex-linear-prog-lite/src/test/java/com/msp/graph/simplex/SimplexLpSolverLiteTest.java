package com.msp.graph.simplex;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SimplexLpSolverLiteTest {

    @Test
    void solvesClassicTwoVariableMaximizationProblem() {
        // Maximize 3x + 2y subject to: x + y <= 4, x <= 2, y <= 3, x,y >= 0 -> optimal at (2, 2) = 10
        var sol = SimplexLpSolverLite.maximize(
                new double[]{3, 2},
                new double[][]{{1, 1}, {1, 0}, {0, 1}},
                new double[]{4, 2, 3}
        );
        assertEquals(10.0, sol.optimalValue(), 1e-6);
        assertEquals(2.0, sol.variables()[0], 1e-6);
        assertEquals(2.0, sol.variables()[1], 1e-6);
    }

    @Test
    void detectsUnboundedLinearProgram() {
        assertThrows(IllegalStateException.class, () -> SimplexLpSolverLite.maximize(
                new double[]{1},
                new double[][]{{-1}},
                new double[]{5}
        ));
    }

    @Test
    void rejectsNegativeRhsInStandardForm() {
        assertThrows(IllegalArgumentException.class, () -> SimplexLpSolverLite.maximize(
                new double[]{1}, new double[][]{{1}}, new double[]{-1}));
    }
}
