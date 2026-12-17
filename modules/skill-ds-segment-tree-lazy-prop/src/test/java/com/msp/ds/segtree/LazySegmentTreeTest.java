package com.msp.ds.segtree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LazySegmentTreeTest {

    @Test
    void supportsRangeAddAndRangeSumQueries() {
        var st = new LazySegmentTree(new long[]{1, 2, 3, 4, 5});
        assertEquals(15L, st.rangeSum(0, 4));
        st.rangeAdd(1, 3, 10); // {1, 12, 13, 14, 5}
        assertEquals(45L, st.rangeSum(0, 4));
        assertEquals(39L, st.rangeSum(1, 3));
        assertEquals(12L, st.rangeSum(1, 1));
    }

    @Test
    void handlesOverlappingLazyUpdates() {
        var st = new LazySegmentTree(6);
        st.rangeAdd(0, 5, 2);
        st.rangeAdd(2, 4, -1);
        assertEquals(9L, st.rangeSum(0, 5));
    }

    @Test
    void rejectsInvalidRanges() {
        var st = new LazySegmentTree(4);
        assertThrows(IllegalArgumentException.class, () -> st.rangeSum(2, 1));
        assertThrows(IllegalArgumentException.class, () -> st.rangeAdd(0, 4, 1));
    }
}
