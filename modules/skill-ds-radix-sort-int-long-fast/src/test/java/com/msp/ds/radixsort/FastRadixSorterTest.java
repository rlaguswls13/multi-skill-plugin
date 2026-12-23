package com.msp.ds.radixsort;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FastRadixSorterTest {

    @Test
    void sortsSignedIntsIncludingExtremes() {
        int[] arr = {42, Integer.MIN_VALUE, -1, 0, Integer.MAX_VALUE, -1000, 7};
        int[] expected = arr.clone();
        Arrays.sort(expected);
        FastRadixSorter.sortInts(arr);
        assertArrayEquals(expected, arr);
    }

    @Test
    void sortsSignedLongsIncludingExtremes() {
        long[] arr = {100L, Long.MIN_VALUE, -5L, 0L, Long.MAX_VALUE, -999_999_999_999L};
        long[] expected = arr.clone();
        Arrays.sort(expected);
        FastRadixSorter.sortLongs(arr);
        assertArrayEquals(expected, arr);
    }

    @Test
    void matchesJdkSortOnRandomIntArray() {
        Random rnd = new Random(12345L);
        int[] arr = new int[2000];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = rnd.nextInt();
        }
        int[] expected = arr.clone();
        Arrays.sort(expected);
        FastRadixSorter.sortInts(arr);
        assertArrayEquals(expected, arr);
    }
}
