package com.msp.prob.hdrhistogram;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HdrHistogramLiteTest {

    @Test
    void tracksMicrosecondLatenciesWithThreeSignificantDigitsPrecision() {
        HdrHistogramLite hdr = HdrHistogramLite.microseconds(60, 3); // up to 60s in us
        Random rng = new Random(2026L);
        int n = 10_000;
        long[] raw = new long[n];

        for (int i = 0; i < n; i++) {
            long latencyUs;
            if (i < 9_500) {
                latencyUs = 500L + rng.nextInt(4_500); // 0.5ms - 5ms
            } else if (i < 9_950) {
                latencyUs = 10_000L + rng.nextInt(90_000); // 10ms - 100ms
            } else {
                latencyUs = 250_000L + rng.nextInt(750_000); // 250ms - 1s tail
            }
            raw[i] = latencyUs;
            hdr.recordValue(latencyUs);
        }
        Arrays.sort(raw);

        assertEquals(n, hdr.totalCount());
        assertEquals(raw[0], hdr.minValue());
        assertEquals(raw[n - 1], hdr.maxValue());

        // 3 significant digits => <= 0.1% relative error
        double[] percentiles = {50.0, 90.0, 95.0, 99.0, 99.9};
        for (double p : percentiles) {
            int exactIdx = Math.max(0, (int) Math.ceil((p / 100.0) * n) - 1);
            long exact = raw[exactIdx];
            long est = hdr.valueAtPercentile(p);
            double relErr = Math.abs(est - exact) / (double) exact;
            assertTrue(relErr <= 0.002,
                    "p" + p + " relative error " + relErr + " exceeded 0.2% (exact=" + exact + ", est=" + est + ")");
        }

        assertEquals(hdr.valueAtPercentile(50.0), hdr.p50());
        assertEquals(hdr.valueAtPercentile(90.0), hdr.p90());
        assertEquals(hdr.valueAtPercentile(95.0), hdr.p95());
        assertEquals(hdr.valueAtPercentile(99.0), hdr.p99());
        assertEquals(hdr.valueAtPercentile(99.9), hdr.p999());
    }

    @Test
    void computesAccurateMeanAndStdDevAcrossBuckets() {
        HdrHistogramLite hdr = HdrHistogramLite.create(1_000_000L, 3);
        double sum = 0.0;
        int n = 1_000;
        for (int i = 1; i <= n; i++) {
            long v = i * 100L;
            hdr.recordValue(v);
            sum += v;
        }
        double exactMean = sum / n;
        double varSum = 0.0;
        for (int i = 1; i <= n; i++) {
            double d = (i * 100L) - exactMean;
            varSum += d * d;
        }
        double exactStdDev = Math.sqrt(varSum / n);

        assertEquals(exactMean, hdr.mean(), exactMean * 0.002);
        assertEquals(exactStdDev, hdr.stdDev(), exactStdDev * 0.005);
    }

    @Test
    void mergeCombinesCompatibleHistogramsExactly() {
        HdrHistogramLite shardA = HdrHistogramLite.create(1_000_000L, 3);
        HdrHistogramLite shardB = HdrHistogramLite.create(1_000_000L, 3);

        for (long v = 100; v <= 500; v += 10) {
            shardA.recordValueWithCount(v, 10);
        }
        for (long v = 1_000; v <= 5_000; v += 100) {
            shardB.recordValueWithCount(v, 10);
        }

        HdrHistogramLite merged = HdrHistogramLite.combine(shardA, shardB);
        assertEquals(shardA.totalCount() + shardB.totalCount(), merged.totalCount());
        assertEquals(100L, merged.minValue());
        assertEquals(5_000L, merged.maxValue());
        assertTrue(merged.p99() >= 4_900L && merged.p99() <= 5_000L);
    }

    @Test
    void resetClearsAllStateAndAllowsCleanReuse() {
        HdrHistogramLite hdr = HdrHistogramLite.create(100_000L, 2);
        hdr.recordValue(500L);
        hdr.recordValue(50_000L);
        assertEquals(2L, hdr.totalCount());

        hdr.reset();
        assertTrue(hdr.isEmpty());
        assertEquals(0L, hdr.totalCount());
        assertEquals(0L, hdr.minValue());
        assertEquals(0L, hdr.maxValue());
        assertEquals(0L, hdr.p99());
        assertEquals(0.0, hdr.mean(), 1e-12);
        assertEquals(0.0, hdr.stdDev(), 1e-12);

        hdr.recordValue(123L);
        assertEquals(1L, hdr.totalCount());
        assertEquals(123L, hdr.minValue());
        assertEquals(123L, hdr.maxValue());
        assertEquals(123L, hdr.p50());
    }

    @Test
    void rejectsOutOfRangeValuesAndInvalidConfigurations() {
        assertThrows(IllegalArgumentException.class, () -> HdrHistogramLite.create(1L, 3));
        assertThrows(IllegalArgumentException.class, () -> HdrHistogramLite.create(1_000L, 0));
        assertThrows(IllegalArgumentException.class, () -> HdrHistogramLite.create(1_000L, 6));
        assertThrows(IllegalArgumentException.class, () -> HdrHistogramLite.microseconds(0, 3));

        HdrHistogramLite hdr = HdrHistogramLite.create(10_000L, 2);
        assertThrows(IllegalArgumentException.class, () -> hdr.recordValue(-1L));
        assertThrows(IllegalArgumentException.class, () -> hdr.recordValue(10_001L));
        assertThrows(IllegalArgumentException.class, () -> hdr.recordValueWithCount(100L, 0L));
        assertThrows(IllegalArgumentException.class, () -> hdr.valueAtPercentile(-0.1));
        assertThrows(IllegalArgumentException.class, () -> hdr.valueAtPercentile(100.1));

        HdrHistogramLite incompatible = HdrHistogramLite.create(10_000L, 3);
        assertThrows(IllegalArgumentException.class, () -> hdr.merge(incompatible));
    }
}
