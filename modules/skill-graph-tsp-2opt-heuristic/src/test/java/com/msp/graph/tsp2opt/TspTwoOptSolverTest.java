package com.msp.graph.tsp2opt;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class TspTwoOptSolverTest {

    @Test
    void findsOptimalTourOnUnitSquare() {
        double d = Math.sqrt(2.0);
        double[][] m = {
                {0, 1, d, 1},
                {1, 0, 1, d},
                {d, 1, 0, 1},
                {1, d, 1, 0}
        };
        var res = TspTwoOptSolver.solve(m);
        assertEquals(4, res.route().size());
        assertEquals(4, new HashSet<>(res.route()).size());
        assertEquals(4.0, res.totalDistance(), 1e-9);
    }

    @Test
    void handlesSingleCityAndEmptyMatrix() {
        assertEquals(0.0, TspTwoOptSolver.solve(new double[0][0]).totalDistance(), 1e-9);
        assertEquals(0.0, TspTwoOptSolver.solve(new double[][]{{0}}).totalDistance(), 1e-9);
    }

    @Test
    void rejectsNonSquareMatrix() {
        assertThrows(IllegalArgumentException.class, () -> TspTwoOptSolver.solve(new double[][]{{0, 1}}));
    }
}
