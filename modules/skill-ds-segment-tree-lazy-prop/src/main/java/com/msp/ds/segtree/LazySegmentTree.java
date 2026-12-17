package com.msp.ds.segtree;

/**
 * Pure Java Lazy-Propagation Segment Tree supporting O(log n) range-add updates and range-sum queries.
 */
public final class LazySegmentTree {

    private final int n;
    private final long[] tree;
    private final long[] lazy;

    public LazySegmentTree(long[] initial) {
        if (initial == null || initial.length == 0) {
            throw new IllegalArgumentException("initial array must not be empty");
        }
        this.n = initial.length;
        this.tree = new long[4 * n];
        this.lazy = new long[4 * n];
        build(initial, 1, 0, n - 1);
    }

    public LazySegmentTree(int size) {
        this(new long[size]);
    }

    public void rangeAdd(int left, int right, long delta) {
        validateRange(left, right);
        update(1, 0, n - 1, left, right, delta);
    }

    public long rangeSum(int left, int right) {
        validateRange(left, right);
        return query(1, 0, n - 1, left, right);
    }

    public int size() {
        return n;
    }

    private void build(long[] arr, int node, int start, int end) {
        if (start == end) {
            tree[node] = arr[start];
            return;
        }
        int mid = (start + end) >>> 1;
        build(arr, node * 2, start, mid);
        build(arr, node * 2 + 1, mid + 1, end);
        tree[node] = tree[node * 2] + tree[node * 2 + 1];
    }

    private void push(int node, int start, int end) {
        if (lazy[node] != 0L) {
            int mid = (start + end) >>> 1;
            int leftChild = node * 2;
            int rightChild = leftChild + 1;
            long val = lazy[node];
            tree[leftChild] += val * (mid - start + 1);
            lazy[leftChild] += val;
            tree[rightChild] += val * (end - mid);
            lazy[rightChild] += val;
            lazy[node] = 0L;
        }
    }

    private void update(int node, int start, int end, int l, int r, long delta) {
        if (l <= start && end <= r) {
            tree[node] += delta * (end - start + 1);
            lazy[node] += delta;
            return;
        }
        push(node, start, end);
        int mid = (start + end) >>> 1;
        if (l <= mid) update(node * 2, start, mid, l, r, delta);
        if (r > mid) update(node * 2 + 1, mid + 1, end, l, r, delta);
        tree[node] = tree[node * 2] + tree[node * 2 + 1];
    }

    private long query(int node, int start, int end, int l, int r) {
        if (l <= start && end <= r) {
            return tree[node];
        }
        push(node, start, end);
        int mid = (start + end) >>> 1;
        long sum = 0L;
        if (l <= mid) sum += query(node * 2, start, mid, l, r);
        if (r > mid) sum += query(node * 2 + 1, mid + 1, end, l, r);
        return sum;
    }

    private void validateRange(int l, int r) {
        if (l < 0 || r >= n || l > r) {
            throw new IllegalArgumentException("Invalid range [" + l + ", " + r + "] for size " + n);
        }
    }
}
