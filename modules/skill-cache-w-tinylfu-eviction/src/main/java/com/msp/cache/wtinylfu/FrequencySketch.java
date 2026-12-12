package com.msp.cache.wtinylfu;

import java.util.Arrays;

/**
 * Compact 4-bit Count-Min Sketch (4 hash rows, 16 counters packed per {@code long})
 * with periodic halving/reset for W-TinyLFU frequency admission filtering.
 */
final class FrequencySketch {

    private static final long RESET_MASK = 0x7777777777777777L;
    private static final long ONE_MASK = 0x1111111111111111L;
    private static final long[] SEED = {
            0xc3a5c85c97cb3127L,
            0xb492b66fbe98f273L,
            0x9ae16a3b2f90404fL,
            0xcbf29ce484222325L
    };

    private final long[] table;
    private final int tableMask;
    private final int sampleSize;
    private int size;
    private long resets;

    FrequencySketch(int maximumSize) {
        int cap = Math.max(1, maximumSize);
        int tableLen = ceilingPowerOfTwo(Math.max(8, cap));
        this.table = new long[tableLen];
        this.tableMask = tableLen - 1;
        this.sampleSize = (cap >= (Integer.MAX_VALUE / 10)) ? Integer.MAX_VALUE : Math.max(10, cap * 10);
    }

    int frequency(Object key) {
        int hash = spread(key.hashCode());
        int start = (hash & 3) << 2;
        int min = Integer.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            int index = indexOf(hash, i);
            int shift = (start + i) << 2;
            int count = (int) ((table[index] >>> shift) & 0xfL);
            if (count < min) {
                min = count;
            }
        }
        return min;
    }

    void increment(Object key) {
        int hash = spread(key.hashCode());
        int start = (hash & 3) << 2;
        boolean added = false;
        for (int i = 0; i < 4; i++) {
            int index = indexOf(hash, i);
            added |= incrementAt(index, start + i);
        }
        if (added && ++size >= sampleSize) {
            reset();
        }
    }

    long resetCount() {
        return resets;
    }

    void clear() {
        Arrays.fill(table, 0L);
        size = 0;
        resets = 0;
    }

    private boolean incrementAt(int tableIndex, int counterIndex) {
        int shift = counterIndex << 2;
        long mask = 0xfL << shift;
        if ((table[tableIndex] & mask) != mask) {
            table[tableIndex] += (1L << shift);
            return true;
        }
        return false;
    }

    private void reset() {
        int count = 0;
        for (int i = 0; i < table.length; i++) {
            count += Long.bitCount(table[i] & ONE_MASK);
            table[i] = (table[i] >>> 1) & RESET_MASK;
        }
        size = (size - (count >>> 2)) >>> 1;
        resets++;
    }

    private int indexOf(int item, int i) {
        long hash = (item + SEED[i]) * SEED[i];
        hash += (hash >>> 32);
        return ((int) hash) & tableMask;
    }

    private static int spread(int x) {
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        return (x >>> 16) ^ x;
    }

    private static int ceilingPowerOfTwo(int x) {
        int n = Integer.highestOneBit(x - 1) << 1;
        return (n <= 0) ? 1 : n;
    }
}
