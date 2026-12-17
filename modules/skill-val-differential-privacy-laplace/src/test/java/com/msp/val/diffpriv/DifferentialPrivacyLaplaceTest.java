package com.msp.val.diffpriv;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DifferentialPrivacyLaplaceTest {

    @Test
    void addsZeroMeanLaplaceNoiseAroundTrueValue() {
        var dp = new DifferentialPrivacyLaplace(1000.0, new Random(42L));
        double sum = 0.0;
        int n = 500;
        for (int i = 0; i < n; i++) {
            sum += dp.addLaplaceNoise(100.0, 1.0, 1.0);
        }
        double mean = sum / n;
        assertEquals(100.0, mean, 1.0);
    }

    @Test
    void enforcesCumulativeEpsilonBudget() {
        var dp = new DifferentialPrivacyLaplace(1.0, new Random(1L));
        dp.addLaplaceNoise(50.0, 1.0, 0.6);
        assertEquals(0.4, dp.remainingBudget(), 1e-9);
        assertThrows(IllegalStateException.class, () -> dp.addLaplaceNoise(50.0, 1.0, 0.5));
    }

    @Test
    void validatesParameters() {
        assertThrows(IllegalArgumentException.class, () -> new DifferentialPrivacyLaplace(0.0));
        var dp = new DifferentialPrivacyLaplace(1.0, new Random(1L));
        assertThrows(IllegalArgumentException.class, () -> dp.addLaplaceNoise(1.0, -1.0, 0.5));
    }
}
