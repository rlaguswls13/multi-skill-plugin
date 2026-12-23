package com.msp.ds.rankselect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompactRankSelectBitSetTest {

    @Test
    void computesRank1AcrossMultipleWords() {
        CompactRankSelectBitSet bs = CompactRankSelectBitSet.fromBitIndices(200, 0, 5, 63, 64, 130);
        assertEquals(1, bs.rank1(0));
        assertEquals(2, bs.rank1(5));
        assertEquals(3, bs.rank1(63));
        assertEquals(4, bs.rank1(64));
        assertEquals(5, bs.rank1(199));
    }

    @Test
    void computesSelect1AcrossMultipleWords() {
        CompactRankSelectBitSet bs = CompactRankSelectBitSet.fromBitIndices(200, 3, 63, 64, 150);
        assertEquals(3, bs.select1(1));
        assertEquals(63, bs.select1(2));
        assertEquals(64, bs.select1(3));
        assertEquals(150, bs.select1(4));
        assertEquals(-1, bs.select1(5));
    }

    @Test
    void verifiesBitAccessAndTotalOnes() {
        CompactRankSelectBitSet bs = CompactRankSelectBitSet.fromBitIndices(100, 10, 20);
        assertTrue(bs.get(10));
        assertFalse(bs.get(11));
        assertEquals(2, bs.totalOnes());
    }
}
