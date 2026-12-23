package com.msp.test.cdfplot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LatencyCdfAsciiPlotterTest {

    @Test
    void computesLinearInterpolatedPercentiles() {
        double[] samples = {10, 20, 30, 40, 50};
        assertEquals(30.0, LatencyCdfAsciiPlotter.percentile(samples, 50), 1e-9);
        assertEquals(50.0, LatencyCdfAsciiPlotter.percentile(samples, 100), 1e-9);
        assertEquals(10.0, LatencyCdfAsciiPlotter.percentile(samples, 0), 1e-9);
    }

    @Test
    void rendersAsciiCdfChart() {
        String chart = LatencyCdfAsciiPlotter.renderAsciiCdf(new double[]{5, 10, 20, 40, 100}, 10);
        assertTrue(chart.contains("P050 |"));
        assertTrue(chart.contains("P099 |"));
        assertTrue(chart.contains("##########"));
    }

    @Test
    void rejectsEmptyInputOrInvalidPercentile() {
        assertThrows(IllegalArgumentException.class, () -> LatencyCdfAsciiPlotter.percentile(new double[0], 50));
        assertThrows(IllegalArgumentException.class, () -> LatencyCdfAsciiPlotter.percentile(new double[]{1}, 101));
    }
}
