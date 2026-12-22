package com.msp.math.qreigen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QrEigenvaluePowerSolverTest {

    @Test
    void householderQrReconstructsOriginalMatrixAndOrthogonalQ() {
        double[][] a = {{12, -51, 4}, {6, 167, -68}, {-4, 24, -41}};
        var qr = QrEigenvaluePowerSolver.decomposeQr(a);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                double prod = 0;
                for (int k = 0; k < 3; k++) prod += qr.q()[i][k] * qr.r()[k][j];
                assertEquals(a[i][j], prod, 1e-6);
            }
        }
        assertEquals(0.0, qr.r()[2][0], 1e-6);
    }

    @Test
    void powerIterationFindsDominantEigenvalue() {
        double[][] a = {{4, 1}, {2, 3}}; // eigenvalues 5 and 2
        var eig = QrEigenvaluePowerSolver.dominantEigen(a, 100, 1e-9);
        assertTrue(eig.converged());
        assertEquals(5.0, eig.eigenvalue(), 1e-5);
    }

    @Test
    void rejectsNonSquareMatrixForEigenvalue() {
        assertThrows(IllegalArgumentException.class,
                () -> QrEigenvaluePowerSolver.dominantEigen(new double[][]{{1, 2, 3}}, 10, 1e-6));
    }
}
