package com.msp.prob.olsreg;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LinearRegressionOlsTest {

    @Test
    void fitsExactLineWithRSquaredOne() {
        var model = LinearRegressionOls.fit(new double[]{1, 2, 3, 4}, new double[]{3, 5, 7, 9});
        assertEquals(2.0, model.slope(), 1e-9);
        assertEquals(1.0, model.intercept(), 1e-9);
        assertEquals(1.0, model.rSquared(), 1e-9);
        assertEquals(11.0, model.predict(5.0), 1e-9);
    }

    @Test
    void computesHighRSquaredForNoisyPositiveTrend() {
        var model = LinearRegressionOls.fit(new double[]{1, 2, 3, 4, 5}, new double[]{2.1, 3.9, 6.2, 7.8, 10.1});
        assertEquals(2.0, model.slope(), 0.1);
        assertTrue(model.rSquared() > 0.99);
    }

    @Test
    void rejectsConstantXOrTooFewPoints() {
        assertThrows(IllegalArgumentException.class, () -> LinearRegressionOls.fit(new double[]{2, 2}, new double[]{1, 3}));
        assertThrows(IllegalArgumentException.class, () -> LinearRegressionOls.fit(new double[]{1}, new double[]{1}));
    }
}
