package com.msp.prob.spearman;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpearmanRankCorrelationTest {

    @Test
    void computesPerfectMonotonicPositiveAndNegativeCorrelation() {
        double[] x = {1, 2, 3, 4, 5};
        double[] yPos = {10, 20, 100, 500, 1000};
        double[] yNeg = {50, 40, 30, 20, 10};

        assertEquals(1.0, SpearmanRankCorrelation.correlation(x, yPos), 1e-9);
        assertEquals(-1.0, SpearmanRankCorrelation.correlation(x, yNeg), 1e-9);
    }

    @Test
    void handlesTiedRanksWithAverageRanking() {
        double[] ranks = SpearmanRankCorrelation.rank(new double[]{10, 20, 20, 30});
        assertArrayEquals(new double[]{1.0, 2.5, 2.5, 4.0}, ranks, 1e-9);
    }

    @Test
    void rejectsMismatchedOrTooShortInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> SpearmanRankCorrelation.correlation(new double[]{1}, new double[]{1}));
        assertThrows(IllegalArgumentException.class,
                () -> SpearmanRankCorrelation.correlation(new double[]{1, 2}, new double[]{1}));
    }
}
