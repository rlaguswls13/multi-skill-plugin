package com.msp.prob.logreg;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogisticRegressionSgdTest {

    @Test
    void learnsLinearlySeparableBinaryClasses() {
        var clf = new LogisticRegressionSgd(2, 0.5);
        for (int epoch = 0; epoch < 100; epoch++) {
            clf.fit(new double[]{2.0, 2.0}, 1);
            clf.fit(new double[]{3.0, 1.5}, 1);
            clf.fit(new double[]{-2.0, -2.0}, 0);
            clf.fit(new double[]{-1.5, -3.0}, 0);
        }
        assertEquals(1, clf.predictClass(new double[]{2.5, 2.5}, 0.5));
        assertEquals(0, clf.predictClass(new double[]{-2.5, -2.5}, 0.5));
        assertTrue(clf.predictProbability(new double[]{2.5, 2.5}) > 0.9);
    }

    @Test
    void startsAtBalancedHalfProbability() {
        var clf = new LogisticRegressionSgd(2, 0.1);
        assertEquals(0.5, clf.predictProbability(new double[]{1.0, 2.0}), 1e-12);
    }

    @Test
    void rejectsFeatureDimensionMismatch() {
        var clf = new LogisticRegressionSgd(2, 0.1);
        assertThrows(IllegalArgumentException.class, () -> clf.fit(new double[]{1.0}, 1));
    }
}
