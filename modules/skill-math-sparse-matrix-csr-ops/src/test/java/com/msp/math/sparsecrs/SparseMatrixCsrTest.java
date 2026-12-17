package com.msp.math.sparsecrs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SparseMatrixCsrTest {

    @Test
    void multipliesSparseMatrixByVector() {
        double[][] dense = {
                {1, 0, 2},
                {0, 3, 0},
                {4, 0, 5}
        };
        var csr = SparseMatrixCsr.fromDense(dense);
        assertEquals(5, csr.nonZeroCount());
        assertEquals(3.0, csr.get(1, 1), 1e-9);
        assertEquals(0.0, csr.get(0, 1), 1e-9);

        double[] y = csr.multiplyVector(new double[]{1, 2, 3});
        assertArrayEquals(new double[]{7.0, 6.0, 19.0}, y, 1e-9);
    }

    @Test
    void transposesCsrMatrixCorrectly() {
        double[][] dense = {
                {1, 0, 2},
                {0, 3, 4}
        };
        var t = SparseMatrixCsr.fromDense(dense).transpose();
        assertEquals(3, t.rows());
        assertEquals(2, t.cols());
        assertEquals(2.0, t.get(2, 0), 1e-9);
        assertEquals(4.0, t.get(2, 1), 1e-9);
    }

    @Test
    void rejectsDimensionMismatch() {
        var csr = SparseMatrixCsr.fromDense(new double[][]{{1, 2}});
        assertThrows(IllegalArgumentException.class, () -> csr.multiplyVector(new double[]{1}));
    }
}
