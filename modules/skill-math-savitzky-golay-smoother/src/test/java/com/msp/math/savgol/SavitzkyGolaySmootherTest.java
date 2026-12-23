package com.msp.math.savgol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavitzkyGolaySmootherTest {

    @Test
    void preservesConstantAndQuadraticSignals() {
        double[] quad = {0, 1, 4, 9, 16, 25, 36};
        double[] s5 = SavitzkyGolaySmoother.smooth5(quad);
        assertEquals(quad[2], s5[2], 1e-9);
        assertEquals(quad[3], s5[3], 1e-9);
        assertEquals(quad[4], s5[4], 1e-9);
    }

    @Test
    void attenuatesSingleSpikeNoise() {
        double[] noisy = {1, 1, 1, 10, 1, 1, 1};
        double[] s7 = SavitzkyGolaySmoother.smooth7(noisy);
        assertTrue(s7[3] < 5.0);
    }

    @Test
    void returnsCopyWhenSignalShorterThanWindow() {
        double[] shortSig = {1, 2, 3};
        assertArrayEquals(shortSig, SavitzkyGolaySmoother.smooth5(shortSig), 1e-9);
    }
}
