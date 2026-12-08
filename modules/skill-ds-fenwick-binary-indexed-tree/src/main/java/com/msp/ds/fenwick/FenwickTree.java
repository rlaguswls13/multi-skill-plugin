package com.msp.ds.fenwick;

import java.util.Objects;

/**
 * O(log N) Fenwick Tree (Binary Indexed Tree) over a 0-indexed {@code long} sequence.
 * <p>
 * Supports:
 * <ul>
 *     <li>O(log N) point addition ({@link #add}) and point assignment ({@link #set})</li>
 *     <li>O(1) point retrieval ({@link #get})</li>
 *     <li>O(log N) prefix sum ({@link #prefixSum}) and inclusive range sum ({@link #rangeSum})</li>
 *     <li>O(log N) binary-lifting {@link #lowerBound} search on non-negative prefix sums</li>
 *     <li>O(N) linear-time construction via {@link #of(long...)}</li>
 * </ul>
 */
public final class FenwickTree {

    private final int size;
    private final long[] tree;   // 1-indexed BIT array
    private final long[] values; // 0-indexed point values for O(1) get and O(log N) set

    /**
     * Creates a zero-initialized Fenwick Tree of the given {@code size}.
     *
     * @param size number of elements (must be {@code >= 0})
     */
    public FenwickTree(int size) {
        if (size < 0) {
            throw new IllegalArgumentException("size must be >= 0, got: " + size);
        }
        this.size = size;
        this.tree = new long[size + 1];
        this.values = new long[size];
    }

    /**
     * Builds a Fenwick Tree from initial values in O(N) time.
     */
    public static FenwickTree of(long... initialValues) {
        Objects.requireNonNull(initialValues, "initialValues must not be null");
        FenwickTree bit = new FenwickTree(initialValues.length);
        System.arraycopy(initialValues, 0, bit.values, 0, initialValues.length);
        for (int i = 1; i <= initialValues.length; i++) {
            bit.tree[i] += initialValues[i - 1];
            int parent = i + (i & -i);
            if (parent <= initialValues.length) {
                bit.tree[parent] += bit.tree[i];
            }
        }
        return bit;
    }

    /**
     * Adds {@code delta} to the element at 0-based {@code index} in O(log N) time.
     */
    public void add(int index, long delta) {
        checkIndex(index);
        values[index] += delta;
        for (int i = index + 1; i <= size; i += (i & -i)) {
            tree[i] += delta;
        }
    }

    /**
     * Sets the element at 0-based {@code index} to {@code newValue} in O(log N) time.
     */
    public void set(int index, long newValue) {
        checkIndex(index);
        long delta = newValue - values[index];
        if (delta != 0L) {
            add(index, delta);
        }
    }

    /**
     * Returns the current value at 0-based {@code index} in O(1) time.
     */
    public long get(int index) {
        checkIndex(index);
        return values[index];
    }

    /**
     * Computes the inclusive prefix sum {@code sum(values[0..index])} in O(log N) time.
     */
    public long prefixSum(int index) {
        checkIndex(index);
        long sum = 0L;
        for (int i = index + 1; i > 0; i -= (i & -i)) {
            sum += tree[i];
        }
        return sum;
    }

    /**
     * Computes the inclusive range sum {@code sum(values[left..right])} in O(log N) time.
     */
    public long rangeSum(int left, int right) {
        checkIndex(left);
        checkIndex(right);
        if (left > right) {
            throw new IllegalArgumentException("left (" + left + ") must be <= right (" + right + ")");
        }
        return left == 0 ? prefixSum(right) : prefixSum(right) - prefixSum(left - 1);
    }

    /**
     * Returns the total sum of all elements, or {@code 0} if the tree is empty.
     */
    public long totalSum() {
        return size == 0 ? 0L : prefixSum(size - 1);
    }

    /**
     * Finds the smallest 0-based index {@code i} such that {@code prefixSum(i) >= targetPrefixSum}
     * using O(log N) binary lifting.
     * <p>
     * <b>Precondition</b>: all element values in the tree must be non-negative ({@code >= 0}) so
     * prefix sums are monotonically non-decreasing.
     *
     * @param targetPrefixSum target cumulative sum
     * @return smallest 0-based index {@code i} with {@code prefixSum(i) >= targetPrefixSum},
     * or {@code -1} if the tree is empty or {@code totalSum() < targetPrefixSum}
     */
    public int lowerBound(long targetPrefixSum) {
        if (size == 0) {
            return -1;
        }
        if (targetPrefixSum <= 0L) {
            return 0;
        }
        int pos = 0;
        long accumulated = 0L;
        int bitMask = Integer.highestOneBit(size);
        for (int step = bitMask; step > 0; step >>= 1) {
            int next = pos + step;
            if (next <= size && accumulated + tree[next] < targetPrefixSum) {
                pos = next;
                accumulated += tree[next];
            }
        }
        // pos is the largest 1-based index with prefixSum < targetPrefixSum,
        // so 0-based answer is pos (which corresponds to 1-based pos + 1).
        return pos < size ? pos : -1;
    }

    /**
     * Returns the number of elements in the tree.
     */
    public int size() {
        return size;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + size);
        }
    }
}
