package com.msp.ds.rankselect;

/**
 * Pure Java 21 succinct BitVector with O(1) rank1 and O(log W) select1 queries.
 */
public final class CompactRankSelectBitSet {

    private final int length;
    private final long[] words;
    private final int[] prefixPopcounts; // cumulative 1-bits before word i
    private final int totalOnes;

    private CompactRankSelectBitSet(int length, long[] words) {
        this.length = length;
        this.words = words;
        this.prefixPopcounts = new int[words.length + 1];
        int sum = 0;
        for (int i = 0; i < words.length; i++) {
            prefixPopcounts[i] = sum;
            sum += Long.bitCount(words[i]);
        }
        prefixPopcounts[words.length] = sum;
        this.totalOnes = sum;
    }

    public static CompactRankSelectBitSet fromBitIndices(int length, int... setIndices) {
        if (length <= 0) {
            throw new IllegalArgumentException("length must be positive");
        }
        long[] words = new long[(length + 63) >>> 6];
        for (int idx : setIndices) {
            if (idx < 0 || idx >= length) {
                throw new IndexOutOfBoundsException("Bit index out of bounds: " + idx);
            }
            words[idx >>> 6] |= (1L << (idx & 63));
        }
        return new CompactRankSelectBitSet(length, words);
    }

    public boolean get(int index) {
        checkIndex(index);
        return ((words[index >>> 6] >>> (index & 63)) & 1L) != 0L;
    }

    /** Returns count of 1-bits in [0, index] inclusive. */
    public int rank1(int index) {
        checkIndex(index);
        int wordIdx = index >>> 6;
        int bitOffset = index & 63;
        long mask = bitOffset == 63 ? -1L : ((1L << (bitOffset + 1)) - 1L);
        return prefixPopcounts[wordIdx] + Long.bitCount(words[wordIdx] & mask);
    }

    /** Returns 0-based bit position of the k-th 1-bit (1-based k), or -1 if k > totalOnes. */
    public int select1(int k) {
        if (k <= 0 || k > totalOnes) {
            return -1;
        }
        int lo = 0;
        int hi = words.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (prefixPopcounts[mid] < k) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        int rem = k - prefixPopcounts[lo];
        long w = words[lo];
        while (rem > 1) {
            w &= (w - 1); // clear lowest set bit
            rem--;
        }
        return (lo << 6) + Long.numberOfTrailingZeros(w);
    }

    public int totalOnes() {
        return totalOnes;
    }

    public int length() {
        return length;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= length) {
            throw new IndexOutOfBoundsException("Index " + index + " out of [0, " + length + ")");
        }
    }
}
