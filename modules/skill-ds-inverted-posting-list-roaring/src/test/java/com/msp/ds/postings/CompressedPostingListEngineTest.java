package com.msp.ds.postings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompressedPostingListEngineTest {

    @Test
    void roundTripsDeltaVarintAndCompresses() {
        int[] docs = {10, 11, 13, 200, 10_000};
        byte[] encoded = CompressedPostingListEngine.encodeDeltaVarint(docs);
        assertTrue(encoded.length < docs.length * 4);
        assertArrayEquals(docs, CompressedPostingListEngine.decodeDeltaVarint(encoded));
    }

    @Test
    void computesIntersectAndUnion() {
        int[] a = {1, 3, 5, 7};
        int[] b = {3, 4, 7, 9};
        assertArrayEquals(new int[]{3, 7}, CompressedPostingListEngine.intersect(a, b));
        assertArrayEquals(new int[]{1, 3, 4, 5, 7, 9}, CompressedPostingListEngine.union(a, b));
    }

    @Test
    void rejectsUnsortedPostingList() {
        assertThrows(IllegalArgumentException.class,
                () -> CompressedPostingListEngine.encodeDeltaVarint(new int[]{5, 3}));
    }
}
