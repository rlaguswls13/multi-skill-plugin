package com.msp.math.svdlite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LowRankSvdApproximatorTest {

    @Test
    void reconstructsRank2MatrixAccurately() {
        double[][] a = {{3, 1, 1}, {-1, 3, 1}};
        var svd = LowRankSvdApproximator.decompose(a, 2, 100);
        assertTrue(svd.singularValues()[0] >= svd.singularValues()[1]);
        double[][] rec = svd.reconstruct();
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a[0].length; j++) {
                assertEquals(a[i][j], rec[i][j], 1e-4);
            }
        }
    }

    @Test
    void rank1ApproximationCapturesExactRank1Matrix() {
        double[][] a = {{2, 4, 6}, {3, 6, 9}, {1, 2, 3}};
        var svd = LowRankSvdApproximator.decompose(a, 1, 80);
        double[][] rec = svd.reconstruct();
        assertEquals(9.0, rec[1][2], 1e-4);
    }

    @Test
    void rejectsEmptyMatrixOrNonPositiveRank() {
        assertThrows(IllegalArgumentException.class, () -> LowRankSvdApproximator.decompose(new double[0][0], 1, 10));
        assertThrows(IllegalArgumentException.class, () -> LowRankSvdApproximator.decompose(new double[][]{{1}}, 0, 10));
    }
}
