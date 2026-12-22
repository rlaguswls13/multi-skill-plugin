package com.msp.math.cubicspline;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NaturalCubicSplineInterpolatorTest {

    @Test
    void passesThroughAllKnotsAndInterpolatesLinearFunctionExactly() {
        var spline = NaturalCubicSplineInterpolator.fit(new double[]{0, 1, 2, 3}, new double[]{1, 3, 5, 7});
        assertEquals(1.0, spline.interpolate(0.0), 1e-9);
        assertEquals(4.0, spline.interpolate(1.5), 1e-9);
        assertEquals(7.0, spline.interpolate(3.0), 1e-9);
    }

    @Test
    void smoothlyInterpolatesSineCurve() {
        double[] xs = {0.0, Math.PI / 4, Math.PI / 2, 3 * Math.PI / 4, Math.PI};
        double[] ys = new double[xs.length];
        for (int i = 0; i < xs.length; i++) ys[i] = Math.sin(xs[i]);
        var spline = NaturalCubicSplineInterpolator.fit(xs, ys);
        assertEquals(Math.sin(1.0), spline.interpolate(1.0), 0.02);
    }

    @Test
    void rejectsNonIncreasingKnotsOrOutOfBoundsQuery() {
        assertThrows(IllegalArgumentException.class,
                () -> NaturalCubicSplineInterpolator.fit(new double[]{0, 2, 1}, new double[]{0, 1, 2}));
        var spline = NaturalCubicSplineInterpolator.fit(new double[]{0, 1, 2}, new double[]{0, 1, 4});
        assertThrows(IllegalArgumentException.class, () -> spline.interpolate(3.0));
    }
}
