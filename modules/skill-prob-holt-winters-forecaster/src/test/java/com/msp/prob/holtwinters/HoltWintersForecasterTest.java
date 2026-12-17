package com.msp.prob.holtwinters;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HoltWintersForecasterTest {

    @Test
    void forecastsPeriodicLinearTrendAccurately() {
        int m = 4;
        double[] pattern = {-5.0, 0.0, 5.0, 0.0};
        double[] series = new double[16];
        for (int t = 0; t < series.length; t++) {
            series[t] = 100.0 + 2.0 * t + pattern[t % m];
        }

        var hw = new HoltWintersForecaster(0.4, 0.3, 0.3, m);
        double[] next = hw.forecast(series, 4);
        assertEquals(4, next.length);
        // t=16 -> 100 + 32 - 5 = 127; t=18 -> 100 + 36 + 5 = 141
        assertEquals(127.0, next[0], 3.0);
        assertEquals(141.0, next[2], 3.0);
        assertTrue(next[2] > next[0]);
    }

    @Test
    void rejectsInsufficientSeriesLength() {
        var hw = new HoltWintersForecaster(0.3, 0.1, 0.1, 4);
        assertThrows(IllegalArgumentException.class, () -> hw.forecast(new double[]{1, 2, 3, 4}, 2));
    }

    @Test
    void rejectsInvalidHyperparameters() {
        assertThrows(IllegalArgumentException.class, () -> new HoltWintersForecaster(1.0, 0.2, 0.2, 4));
        assertThrows(IllegalArgumentException.class, () -> new HoltWintersForecaster(0.2, 0.2, 0.2, 1));
    }
}
