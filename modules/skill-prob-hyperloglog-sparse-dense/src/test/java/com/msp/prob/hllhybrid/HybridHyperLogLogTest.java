package com.msp.prob.hllhybrid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HybridHyperLogLogTest {

    @Test
    void staysSparseAndExactForSmallCardinality() {
        var hll = new HybridHyperLogLog(10); // m=1024, sparseThreshold=256
        for (int i = 0; i < 100; i++) {
            hll.add("s-" + i);
            hll.add("s-" + i);
        }
        assertEquals(HybridHyperLogLog.Mode.SPARSE, hll.mode());
        assertEquals(100.0, hll.estimate(), 1e-9);
    }

    @Test
    void autoPromotesToDenseAndEstimatesAccurately() {
        var hll = new HybridHyperLogLog(12); // m=4096
        for (int i = 0; i < 20_000; i++) {
            hll.add("user-" + i);
        }
        assertEquals(HybridHyperLogLog.Mode.DENSE, hll.mode());
        double est = hll.estimate();
        assertTrue(Math.abs(est - 20_000.0) / 20_000.0 < 0.05, "HLL est=" + est);
    }

    @Test
    void mergesSparseWithDenseCleanly() {
        var sparse = new HybridHyperLogLog(10);
        var dense = new HybridHyperLogLog(10);
        for (int i = 0; i < 50; i++) sparse.add("a-" + i);
        for (int i = 0; i < 2000; i++) dense.add("b-" + i);

        assertEquals(HybridHyperLogLog.Mode.SPARSE, sparse.mode());
        assertEquals(HybridHyperLogLog.Mode.DENSE, dense.mode());

        HybridHyperLogLog merged = sparse.merge(dense);
        assertEquals(HybridHyperLogLog.Mode.DENSE, merged.mode());
        assertTrue(Math.abs(merged.estimate() - 2050.0) / 2050.0 < 0.08);
    }

    @Test
    void mergesTwoSparseSketchesKeepingSparseWhenUnderThreshold() {
        var a = new HybridHyperLogLog(10);
        var b = new HybridHyperLogLog(10);
        for (int i = 0; i < 30; i++) a.add("x-" + i);
        for (int i = 20; i < 50; i++) b.add("x-" + i);

        HybridHyperLogLog merged = a.merge(b);
        assertEquals(HybridHyperLogLog.Mode.SPARSE, merged.mode());
        assertEquals(50.0, merged.estimate(), 1e-9);
    }

    @Test
    void rejectsInvalidPrecisionOrMismatchedMerge() {
        assertThrows(IllegalArgumentException.class, () -> new HybridHyperLogLog(2));
        assertThrows(IllegalArgumentException.class, () -> new HybridHyperLogLog(20));
        assertThrows(IllegalArgumentException.class, () -> new HybridHyperLogLog(8).merge(new HybridHyperLogLog(10)));
    }
}
