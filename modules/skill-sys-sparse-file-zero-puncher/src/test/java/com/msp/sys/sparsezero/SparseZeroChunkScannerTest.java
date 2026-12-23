package com.msp.sys.sparsezero;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SparseZeroChunkScannerTest {

    @Test
    void punchesZeroHolesAndMaterializesExactBytes() {
        byte[] raw = new byte[100];
        raw[0] = 7; raw[1] = 8;
        raw[98] = 9; raw[99] = 10;

        var sparse = SparseZeroChunkScanner.scan(raw, 16);
        assertEquals(2, sparse.extents().size());
        assertEquals(96L, sparse.zeroHoleBytes());
        assertEquals(0.96, sparse.sparsityRatio(), 1e-9);
        assertArrayEquals(raw, SparseZeroChunkScanner.materialize(sparse));
    }

    @Test
    void keepsSmallZeroRunsInsideDataExtent() {
        byte[] raw = new byte[]{1, 0, 0, 2};
        var sparse = SparseZeroChunkScanner.scan(raw, 4);
        assertEquals(1, sparse.extents().size());
        assertEquals(0L, sparse.zeroHoleBytes());
        assertArrayEquals(raw, SparseZeroChunkScanner.materialize(sparse));
    }

    @Test
    void rejectsNonPositiveMinHoleBytes() {
        assertThrows(IllegalArgumentException.class, () -> SparseZeroChunkScanner.scan(new byte[4], 0));
    }
}
