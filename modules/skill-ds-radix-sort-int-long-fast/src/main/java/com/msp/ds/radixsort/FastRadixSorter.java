package com.msp.ds.radixsort;

import java.util.Objects;

/**
 * Pure Java 21 O(N) LSD Radix Sort for signed int[] and long[] arrays.
 */
public final class FastRadixSorter {

    private FastRadixSorter() {
    }

    public static void sortInts(int[] arr) {
        Objects.requireNonNull(arr, "arr must not be null");
        int n = arr.length;
        if (n <= 1) {
            return;
        }
        int[] aux = new int[n];
        int[] src = arr;
        int[] dst = aux;

        for (int pass = 0; pass < 4; pass++) {
            int shift = pass * 8;
            int[] count = new int[256];
            for (int v : src) {
                int bucket = (v >>> shift) & 0xFF;
                if (pass == 3) {
                    bucket ^= 0x80; // flip sign bit for signed ordering
                }
                count[bucket]++;
            }
            int sum = 0;
            for (int i = 0; i < 256; i++) {
                int c = count[i];
                count[i] = sum;
                sum += c;
            }
            for (int v : src) {
                int bucket = (v >>> shift) & 0xFF;
                if (pass == 3) {
                    bucket ^= 0x80;
                }
                dst[count[bucket]++] = v;
            }
            int[] tmp = src;
            src = dst;
            dst = tmp;
        }
        if (src != arr) {
            System.arraycopy(src, 0, arr, 0, n);
        }
    }

    public static void sortLongs(long[] arr) {
        Objects.requireNonNull(arr, "arr must not be null");
        int n = arr.length;
        if (n <= 1) {
            return;
        }
        long[] aux = new long[n];
        long[] src = arr;
        long[] dst = aux;

        for (int pass = 0; pass < 8; pass++) {
            int shift = pass * 8;
            int[] count = new int[256];
            for (long v : src) {
                int bucket = (int) ((v >>> shift) & 0xFFL);
                if (pass == 7) {
                    bucket ^= 0x80;
                }
                count[bucket]++;
            }
            int sum = 0;
            for (int i = 0; i < 256; i++) {
                int c = count[i];
                count[i] = sum;
                sum += c;
            }
            for (long v : src) {
                int bucket = (int) ((v >>> shift) & 0xFFL);
                if (pass == 7) {
                    bucket ^= 0x80;
                }
                dst[count[bucket]++] = v;
            }
            long[] tmp = src;
            src = dst;
            dst = tmp;
        }
        if (src != arr) {
            System.arraycopy(src, 0, arr, 0, n);
        }
    }
}
