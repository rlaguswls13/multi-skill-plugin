package com.msp.prob.welford;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WelfordStatsTest {

    @Test
    void computesExactMeanVarianceStdDevAndMinMax() {
        // Classic dataset: [2, 4, 4, 4, 5, 5, 7, 9]
        // Mean = 5.0, Population Variance = 4.0, Pop StdDev = 2.0, Sample Variance = 32/7
        WelfordStats stats = WelfordStats.of(2, 4, 4, 4, 5, 5, 7, 9);

        assertEquals(8L, stats.count());
        assertEquals(5.0, stats.mean(), 1e-12);
        assertEquals(4.0, stats.populationVariance(), 1e-12);
        assertEquals(2.0, stats.populationStdDev(), 1e-12);
        assertEquals(32.0 / 7.0, stats.sampleVariance(), 1e-12);
        assertEquals(Math.sqrt(32.0 / 7.0), stats.sampleStdDev(), 1e-12);
        assertEquals(2.0, stats.min(), 1e-12);
        assertEquals(9.0, stats.max(), 1e-12);
    }

    @Test
    void remainsNumericallyStableWithLargeOffsetValues() {
        // Naive E[X^2] - E[X]^2 suffers catastrophic cancellation on 1e9 + {4, 7, 13, 16}
        double offset = 1_000_000_000.0;
        WelfordStats stats = WelfordStats.of(offset + 4.0, offset + 7.0, offset + 13.0, offset + 16.0);

        assertEquals(offset + 10.0, stats.mean(), 1e-9);
        assertEquals(22.5, stats.populationVariance(), 1e-9);
        assertEquals(30.0, stats.sampleVariance(), 1e-9);
    }

    @Test
    void chanParallelMergeMatchesSinglePassExactly() {
        double[] all = {12.5, 18.2, 9.7, 25.0, 31.4, 14.8, 22.1, 19.9, 8.3, 27.6};
        WelfordStats singlePass = WelfordStats.of(all);

        WelfordStats partA = WelfordStats.of(12.5, 18.2, 9.7, 25.0);
        WelfordStats partB = WelfordStats.of(31.4, 14.8, 22.1, 19.9, 8.3, 27.6);
        WelfordStats merged = WelfordStats.combine(partA, partB);

        assertEquals(singlePass.count(), merged.count());
        assertEquals(singlePass.mean(), merged.mean(), 1e-12);
        assertEquals(singlePass.populationVariance(), merged.populationVariance(), 1e-12);
        assertEquals(singlePass.sampleVariance(), merged.sampleVariance(), 1e-12);
        assertEquals(singlePass.min(), merged.min(), 1e-12);
        assertEquals(singlePass.max(), merged.max(), 1e-12);
    }

    @Test
    void handlesEmptySingleElementAndSelfMerge() {
        WelfordStats empty = new WelfordStats();
        assertTrue(empty.isEmpty());
        assertTrue(Double.isNaN(empty.mean()));
        assertTrue(Double.isNaN(empty.populationVariance()));
        assertTrue(Double.isNaN(empty.sampleVariance()));
        assertTrue(Double.isNaN(empty.min()));
        assertTrue(Double.isNaN(empty.max()));

        empty.add(42.0);
        assertEquals(1L, empty.count());
        assertEquals(42.0, empty.mean(), 1e-12);
        assertEquals(0.0, empty.populationVariance(), 1e-12);
        assertTrue(Double.isNaN(empty.sampleVariance()));

        // Merge with empty and self-merge
        WelfordStats nonEmpty = WelfordStats.of(10.0, 20.0);
        nonEmpty.merge(new WelfordStats());
        assertEquals(2L, nonEmpty.count());
        nonEmpty.merge(nonEmpty);
        assertEquals(4L, nonEmpty.count());
        assertEquals(15.0, nonEmpty.mean(), 1e-12);
        assertEquals(25.0, nonEmpty.populationVariance(), 1e-12);
    }

    @Test
    void rejectsNonFiniteInputsAndSupportsSnapshotAndReset() {
        WelfordStats stats = new WelfordStats();
        assertThrows(IllegalArgumentException.class, () -> stats.add(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> stats.add(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> stats.add(Double.NEGATIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> stats.merge(null));

        stats.addAll(1.0, 2.0, 3.0);
        StatsSnapshot snap = stats.snapshot();
        assertEquals(3L, snap.count());
        assertEquals(2.0, snap.mean(), 1e-12);
        assertEquals(1.0, snap.sampleStdDev(), 1e-12);

        stats.reset();
        assertTrue(stats.isEmpty());
    }
}
