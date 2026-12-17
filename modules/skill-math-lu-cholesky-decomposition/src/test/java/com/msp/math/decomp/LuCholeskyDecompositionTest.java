package com.msp.math.decomp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LuCholeskyDecompositionTest {

    @Test
    void solvesLinearSystemWithPartialPivoting() {
        double[][] a = {
                {2, 1, -1},
                {-3, -1, 2},
                {-2, 1, 2}
        };
        double[] b = {8, -11, -3};
        double[] x = LuCholeskyDecomposition.solveLu(a, b);
        assertArrayEquals(new double[]{2.0, 3.0, -1.0}, x, 1e-9);
    }

    @Test
    void computesCholeskyLowerTriangularFactor() {
        double[][] spd = {
                {4, 12, -16},
                {12, 37, -43},
                {-16, -43, 98}
        };
        double[][] l = LuCholeskyDecomposition.cholesky(spd);
        assertEquals(2.0, l[0][0], 1e-9);
        assertEquals(6.0, l[1][0], 1e-9);
        assertEquals(1.0, l[1][1], 1e-9);
        assertEquals(-8.0, l[2][0], 1e-9);
        assertEquals(5.0, l[2][1], 1e-9);
        assertEquals(3.0, l[2][2], 1e-9);
    }

    @Test
    void rejectsSingularOrNonSpdMatrix() {
        assertThrows(IllegalArgumentException.class,
                () -> LuCholeskyDecomposition.solveLu(new double[][]{{1, 2}, {2, 4}}, new double[]{3, 6}));
        assertThrows(IllegalArgumentException.class,
                () -> LuCholeskyDecomposition.cholesky(new double[][]{{-1, 0}, {0, 1}}));
    }
}
