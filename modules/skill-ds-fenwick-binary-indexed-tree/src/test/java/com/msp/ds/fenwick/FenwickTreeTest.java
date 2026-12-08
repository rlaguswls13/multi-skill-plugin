package com.msp.ds.fenwick;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FenwickTreeTest {

    @Test
    void testLinearConstructionAndPrefixRangeSums() {
        FenwickTree bit = FenwickTree.of(3, 2, -1, 6, 5, 4, -3, 3, 7, 2, 3);
        assertEquals(11, bit.size());
        assertEquals(3, bit.prefixSum(0));
        assertEquals(5, bit.prefixSum(1));
        assertEquals(4, bit.prefixSum(2));
        assertEquals(10, bit.prefixSum(3));
        assertEquals(31, bit.totalSum());

        assertEquals(15, bit.rangeSum(3, 5)); // 6 + 5 + 4
        assertEquals(15, bit.rangeSum(7, 10)); // 3 + 7 + 2 + 3
    }

    @Test
    void testPointAddAndPointSet() {
        FenwickTree bit = new FenwickTree(6);
        bit.add(0, 10);
        bit.add(2, 5);
        bit.add(5, 20);
        assertEquals(35, bit.totalSum());
        assertEquals(15, bit.rangeSum(0, 3));

        bit.set(2, 12); // delta = +7
        assertEquals(12, bit.get(2));
        assertEquals(42, bit.totalSum());
        assertEquals(22, bit.rangeSum(0, 3));

        bit.add(5, -5);
        assertEquals(15, bit.get(5));
        assertEquals(37, bit.totalSum());
    }

    @Test
    void testLowerBoundBinaryLiftingKthOrderStatistic() {
        // Frequency histogram: bucket0=2, bucket1=0, bucket2=3, bucket3=5, bucket4=1
        // Prefix sums:        [2,       2,       5,       10,      11]
        FenwickTree bit = FenwickTree.of(2, 0, 3, 5, 1);

        assertEquals(0, bit.lowerBound(0));
        assertEquals(0, bit.lowerBound(1));
        assertEquals(0, bit.lowerBound(2));
        assertEquals(2, bit.lowerBound(3)); // skips zero-count bucket 1!
        assertEquals(2, bit.lowerBound(5));
        assertEquals(3, bit.lowerBound(6));
        assertEquals(3, bit.lowerBound(10));
        assertEquals(4, bit.lowerBound(11));
        assertEquals(-1, bit.lowerBound(12)); // exceeds totalSum
    }

    @Test
    void testEmptyTreeBehavior() {
        FenwickTree empty = new FenwickTree(0);
        assertEquals(0, empty.size());
        assertEquals(0L, empty.totalSum());
        assertEquals(-1, empty.lowerBound(1));
        assertThrows(IndexOutOfBoundsException.class, () -> empty.get(0));
    }

    @Test
    void testRangeSumMatchesBruteForceAfterUpdates() {
        int n = 64;
        long[] ref = new long[n];
        FenwickTree bit = new FenwickTree(n);

        for (int i = 0; i < n; i++) {
            long val = (i * 17L) % 23;
            ref[i] = val;
            bit.set(i, val);
        }
        for (int i = 0; i < n; i += 3) {
            ref[i] += 11;
            bit.add(i, 11);
        }

        for (int l = 0; l < n; l += 5) {
            for (int r = l; r < n; r += 7) {
                long expected = 0;
                for (int k = l; k <= r; k++) {
                    expected += ref[k];
                }
                assertEquals(expected, bit.rangeSum(l, r));
            }
        }
    }

    @Test
    void testInvalidArgumentsThrow() {
        assertThrows(IllegalArgumentException.class, () -> new FenwickTree(-1));
        assertThrows(NullPointerException.class, () -> FenwickTree.of((long[]) null));

        FenwickTree bit = FenwickTree.of(1, 2, 3);
        assertThrows(IndexOutOfBoundsException.class, () -> bit.add(-1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> bit.add(3, 1));
        assertThrows(IllegalArgumentException.class, () -> bit.rangeSum(2, 1));
    }
}
