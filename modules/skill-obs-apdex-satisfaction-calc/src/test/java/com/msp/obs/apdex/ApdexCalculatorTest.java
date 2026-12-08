package com.msp.obs.apdex;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ApdexCalculatorTest {

    @Test
    void shouldCalculateExactApdexFormula() {
        // T = 500ms -> 6 satisfied, 3 tolerating, 1 frustrated => (6 + 1.5) / 10 = 0.75 (FAIR)
        ApdexReport report = ApdexCalculator.calculate(500.0,
                100, 200, 300, 400, 450, 500,
                600, 1200, 2000,
                2500);

        assertEquals(500.0, report.thresholdMs());
        assertEquals(6, report.satisfiedCount());
        assertEquals(3, report.toleratingCount());
        assertEquals(1, report.frustratedCount());
        assertEquals(10, report.totalCount());
        assertEquals(0.75, report.score(), 1e-9);
        assertEquals(ApdexRating.FAIR, report.rating());
    }

    @Test
    void shouldClassifyExactBoundaryValuesCorrectly() {
        // T = 250ms, 4T = 1000ms
        ApdexReport report = ApdexCalculator.calculate(250.0,
                0.0,      // satisfied
                250.0,    // satisfied (<= T)
                250.001,  // tolerating (> T)
                1000.0,   // tolerating (<= 4T)
                1000.001  // frustrated (> 4T)
        );

        assertEquals(2, report.satisfiedCount());
        assertEquals(2, report.toleratingCount());
        assertEquals(1, report.frustratedCount());
        assertEquals(0.60, report.score(), 1e-9);
        assertEquals(ApdexRating.POOR, report.rating());
    }

    @Test
    void shouldMapAllApdexRatingBandsAccurately() {
        assertEquals(ApdexRating.EXCELLENT, ApdexRating.fromScore(1.00));
        assertEquals(ApdexRating.EXCELLENT, ApdexRating.fromScore(0.94));
        assertEquals(ApdexRating.GOOD, ApdexRating.fromScore(0.939));
        assertEquals(ApdexRating.GOOD, ApdexRating.fromScore(0.85));
        assertEquals(ApdexRating.FAIR, ApdexRating.fromScore(0.849));
        assertEquals(ApdexRating.FAIR, ApdexRating.fromScore(0.70));
        assertEquals(ApdexRating.POOR, ApdexRating.fromScore(0.699));
        assertEquals(ApdexRating.POOR, ApdexRating.fromScore(0.50));
        assertEquals(ApdexRating.UNACCEPTABLE, ApdexRating.fromScore(0.499));
        assertEquals(ApdexRating.UNACCEPTABLE, ApdexRating.fromScore(0.0));
    }

    @Test
    void shouldSupportStatefulRecordingFrustratedErrorsAndReset() {
        ApdexCalculator calc = new ApdexCalculator(200.0);
        calc.recordAll(List.of(50.0, 100.0, 150.0, 180.0));
        calc.recordFrustrated(); // e.g., fast HTTP 500 error

        ApdexReport first = calc.snapshot();
        assertEquals(4, first.satisfiedCount());
        assertEquals(1, first.frustratedCount());
        assertEquals(0.80, first.score(), 1e-9);
        assertEquals(ApdexRating.FAIR, first.rating());

        calc.reset();
        ApdexReport afterReset = calc.snapshot();
        assertEquals(0, afterReset.totalCount());
        assertEquals(1.0, afterReset.score(), 1e-9);
        assertEquals(ApdexRating.EXCELLENT, afterReset.rating());
    }

    @Test
    void shouldReturnPerfectScoreWhenNoSamplesRecorded() {
        ApdexReport report = ApdexCalculator.calculate(300.0);
        assertEquals(0, report.totalCount());
        assertEquals(1.0, report.score(), 1e-9);
        assertEquals(ApdexRating.EXCELLENT, report.rating());
    }

    @Test
    void shouldRejectInvalidThresholdAndLatencyValues() {
        assertThrows(IllegalArgumentException.class, () -> new ApdexCalculator(0.0));
        assertThrows(IllegalArgumentException.class, () -> new ApdexCalculator(-100.0));
        assertThrows(IllegalArgumentException.class, () -> new ApdexCalculator(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new ApdexCalculator(Double.POSITIVE_INFINITY));

        ApdexCalculator calc = new ApdexCalculator(100.0);
        assertThrows(IllegalArgumentException.class, () -> calc.record(-1.0));
        assertThrows(IllegalArgumentException.class, () -> calc.record(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> calc.record(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> ApdexRating.fromScore(1.1));
        assertThrows(IllegalArgumentException.class, () -> ApdexRating.fromScore(-0.1));
    }
}
