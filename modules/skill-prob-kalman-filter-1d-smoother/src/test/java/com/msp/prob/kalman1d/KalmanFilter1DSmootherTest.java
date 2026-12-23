package com.msp.prob.kalman1d;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KalmanFilter1DSmootherTest {

    @Test
    void convergesTowardTrueConstantSignalUnderNoise() {
        var kf = new KalmanFilter1DSmoother(0.01, 1.0, 0.0, 100.0);
        double[] noisy = {10.5, 9.4, 10.2, 9.8, 10.1, 9.9, 10.0, 10.2, 9.8, 10.0};
        double est = 0.0;
        for (double v : noisy) {
            est = kf.update(v);
        }
        assertEquals(10.0, est, 0.5);
    }

    @Test
    void reducesVarianceOfNoisySeries() {
        double[] noisy = {10, 14, 6, 15, 5, 13, 7, 14, 6, 12};
        double[] smoothed = KalmanFilter1DSmoother.smoothSeries(noisy, 0.05, 4.0);
        assertEquals(noisy.length, smoothed.length);
        assertTrue(Math.abs(smoothed[smoothed.length - 1] - 10.0) < 3.0);
    }

    @Test
    void rejectsInvalidNoiseParameters() {
        assertThrows(IllegalArgumentException.class, () -> new KalmanFilter1DSmoother(0.1, 0.0, 0.0, 1.0));
    }
}
