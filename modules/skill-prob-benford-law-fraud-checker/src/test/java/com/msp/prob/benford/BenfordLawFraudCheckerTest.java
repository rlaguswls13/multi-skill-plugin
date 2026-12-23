package com.msp.prob.benford;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BenfordLawFraudCheckerTest {

    @Test
    void flagsUniformlyFabricatedLeadingDigitsAsSuspicious() {
        List<Double> fake = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            for (int d = 1; d <= 9; d++) fake.add(d * 100.0);
        }
        var report = BenfordLawFraudChecker.evaluate(fake, 15.507);
        assertTrue(report.suspicious());
        assertEquals(270, report.sampleCount());
    }

    @Test
    void acceptsGeometricSeriesFollowingBenfordsLaw() {
        List<Double> natural = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            natural.add(Math.pow(1.07, i));
        }
        var report = BenfordLawFraudChecker.evaluate(natural, 15.507);
        assertFalse(report.suspicious());
    }

    @Test
    void handlesZerosAndEmptyInputSafely() {
        var report = BenfordLawFraudChecker.evaluate(Collections.singletonList(0.0), 15.507);
        assertEquals(0, report.sampleCount());
        assertFalse(report.suspicious());
    }
}
