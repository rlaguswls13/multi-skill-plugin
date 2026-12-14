package com.msp.prob.thetasketch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThetaSketchTest {

    @Test
    void countsExactlyBelowKThreshold() {
        var s = new ThetaSketch(256);
        for (int i = 0; i < 100; i++) {
            s.update("user-" + i);
            s.update("user-" + i);
        }
        assertTrue(s.isExact());
        assertEquals(100.0, s.estimate(), 1e-9);
    }

    @Test
    void estimatesLargeCardinalityWithinTolerance() {
        var s = new ThetaSketch(1024);
        for (int i = 0; i < 10_000; i++) {
            s.update("id-" + i);
        }
        assertFalse(s.isExact());
        double est = s.estimate();
        assertTrue(Math.abs(est - 10_000.0) / 10_000.0 < 0.08, "Estimate was " + est);
    }

    @Test
    void computesUnionOfOverlappingSketches() {
        var a = new ThetaSketch(1024);
        var b = new ThetaSketch(1024);
        for (int i = 0; i < 3000; i++) a.update("u-" + i);
        for (int i = 1500; i < 4500; i++) b.update("u-" + i);

        double unionEst = ThetaSketch.union(a, b).estimate();
        assertTrue(Math.abs(unionEst - 4500.0) / 4500.0 < 0.08, "Union est=" + unionEst);
    }

    @Test
    void computesIntersectionAndDifference() {
        var a = new ThetaSketch(1024);
        var b = new ThetaSketch(1024);
        for (int i = 0; i < 2000; i++) a.update("u-" + i);
        for (int i = 1000; i < 3000; i++) b.update("u-" + i);

        double interEst = ThetaSketch.intersection(a, b).estimate();
        double diffEst = ThetaSketch.difference(a, b).estimate();
        assertTrue(Math.abs(interEst - 1000.0) / 1000.0 < 0.15, "Inter est=" + interEst);
        assertTrue(Math.abs(diffEst - 1000.0) / 1000.0 < 0.15, "Diff est=" + diffEst);
    }

    @Test
    void rejectsSmallK() {
        assertThrows(IllegalArgumentException.class, () -> new ThetaSketch(8));
    }
}
