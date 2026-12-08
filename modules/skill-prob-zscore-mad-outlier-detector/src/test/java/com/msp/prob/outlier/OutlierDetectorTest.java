package com.msp.prob.outlier;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OutlierDetectorTest {

    @Test
    void detectsClearSpikeWithZScore() {
        double[] latencies = {20, 21, 19, 20, 22, 18, 20, 21, 19, 20, 21, 19, 20, 20, 250};
        OutlierReport report = OutlierDetector.detectByZScore(latencies, 3.0);

        assertEquals(DetectionMethod.Z_SCORE, report.method());
        assertEquals(1, report.outlierCount());
        OutlierPoint spike = report.outliers().get(0);
        assertEquals(14, spike.index());
        assertEquals(250.0, spike.value(), 1e-12);
        assertTrue(spike.score() > 3.0);
        assertEquals(14, report.inliers().size());
    }

    @Test
    void madRemainsRobustWhenExtremeSpikeMasksZScore() {
        // With small sample and a massive spike, Z-score is masked (|z| < 2.5 < 3.0)
        // whereas MAD modified Z-score easily flags 1000.0
        double[] values = {10.0, 11.0, 12.0, 10.5, 11.5, 9.5, 1000.0};

        OutlierReport zReport = OutlierDetector.detectByZScore(values, 3.0);
        assertEquals(0, zReport.outlierCount(), "Z-score is masked on small sample with extreme spike");

        OutlierReport madReport = OutlierDetector.detectByMad(values, 3.5);
        assertEquals(DetectionMethod.MAD, madReport.method());
        assertEquals(11.0, madReport.center(), 1e-12);
        assertEquals(1.0, madReport.scale(), 1e-12);
        assertEquals(1, madReport.outlierCount());
        OutlierPoint spike = madReport.outliers().get(0);
        assertEquals(6, spike.index());
        assertEquals(0.6745 * (1000.0 - 11.0) / 1.0, spike.score(), 1e-9);
    }

    @Test
    void handlesZeroMadFallbackWhenMajorityValuesAreIdentical() {
        double[] values = {50.0, 50.0, 50.0, 50.0, 50.0, 50.0, 500.0};
        OutlierReport report = OutlierDetector.detectByMad(values, 3.5);

        assertEquals(50.0, report.center(), 1e-12);
        assertEquals(0.0, report.scale(), 1e-12);
        assertEquals(1, report.outlierCount());
        assertEquals(500.0, report.outliers().get(0).value(), 1e-12);
    }

    @Test
    void reportsZeroOutliersForConstantDatasetAndComputesMedianMad() {
        double[] constant = {7.0, 7.0, 7.0, 7.0};
        assertEquals(0, OutlierDetector.detectByZScore(constant).outlierCount());
        assertEquals(0, OutlierDetector.detectByMad(constant).outlierCount());

        double[] even = {10.0, 2.0, 8.0, 4.0}; // sorted: 2, 4, 8, 10 -> median = 6, absDevs = 4, 2, 2, 4 -> MAD = 3
        assertEquals(6.0, OutlierDetector.median(even), 1e-12);
        assertEquals(3.0, OutlierDetector.mad(even), 1e-12);
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(NullPointerException.class, () -> OutlierDetector.detectByZScore(null));
        assertThrows(IllegalArgumentException.class, () -> OutlierDetector.detectByZScore(new double[0]));
        assertThrows(IllegalArgumentException.class, () -> OutlierDetector.detectByZScore(new double[]{1.0, Double.NaN}));
        assertThrows(IllegalArgumentException.class, () -> OutlierDetector.detectByMad(new double[]{1.0, 2.0}, 0.0));
        assertThrows(IllegalArgumentException.class, () -> OutlierDetector.detectByMad(new double[]{1.0, 2.0}, -1.5));
    }
}
