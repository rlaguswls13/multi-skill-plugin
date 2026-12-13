package com.msp.time.intervaltree;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Balanced AVL-augmented Interval Tree supporting {@code O(log N)} insertions,
 * {@code O(log N + K)} point/range overlap queries, {@code O(log N)} early-exit overlap checks,
 * and {@code O(N log N + K)} all-overlapping-pairs detection.
 *
 * @param <T> payload type attached to each interval
 */
public final class IntervalTree<T> {

    private Node<T> root;
    private int size;
    private long sequenceCounter;

    public IntervalTree() {
    }

    public void insert(long start, long end, T payload) {
        insert(new TimeInterval<>(start, end, payload));
    }

    public void insert(Instant start, Instant end, T payload) {
        insert(TimeInterval.of(start, end, payload));
    }

    public void insert(TimeInterval<T> interval) {
        Objects.requireNonNull(interval, "interval must not be null");
        long seq = sequenceCounter++;
        root = insertNode(root, interval, seq);
        size++;
    }

    public void insertAll(Collection<TimeInterval<T>> intervals) {
        Objects.requireNonNull(intervals, "intervals must not be null");
        for (TimeInterval<T> interval : intervals) {
            insert(interval);
        }
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public void clear() {
        root = null;
        size = 0;
        sequenceCounter = 0;
    }

    /**
     * Returns all intervals overlapping half-open {@code [start, end)} sorted by {@code (start, end)}.
     */
    public List<TimeInterval<T>> queryOverlaps(long start, long end) {
        if (end < start) {
            throw new IllegalArgumentException("Query end (" + end + ") must be >= start (" + start + ")");
        }
        List<TimeInterval<T>> result = new ArrayList<>();
        searchOverlaps(root, start, end, result);
        return result;
    }

    public List<TimeInterval<T>> queryOverlaps(Instant start, Instant end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        return queryOverlaps(start.toEpochMilli(), end.toEpochMilli());
    }

    /**
     * Returns all intervals containing {@code point} ({@code start <= point < end}, or point interval {@code start == end == point}).
     */
    public List<TimeInterval<T>> queryPoint(long point) {
        return queryOverlaps(point, point);
    }

    public List<TimeInterval<T>> queryPoint(Instant point) {
        Objects.requireNonNull(point, "point must not be null");
        return queryPoint(point.toEpochMilli());
    }

    /**
     * Fast {@code O(log N)} early-exit check for whether any interval overlaps {@code [start, end)}.
     */
    public boolean hasOverlap(long start, long end) {
        if (end < start) {
            throw new IllegalArgumentException("Query end (" + end + ") must be >= start (" + start + ")");
        }
        return existsOverlap(root, start, end);
    }

    public boolean hasOverlap(Instant start, Instant end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        return hasOverlap(start.toEpochMilli(), end.toEpochMilli());
    }

    /**
     * Returns all stored intervals in sorted {@code (start, end, insertionOrder)} order.
     */
    public List<TimeInterval<T>> allIntervals() {
        List<TimeInterval<T>> out = new ArrayList<>(size);
        inOrder(root, out);
        return out;
    }

    /**
     * Finds all overlapping pairs among stored intervals using sorted sweep-line in {@code O(N log N + K)}.
     */
    public List<IntervalOverlapPair<T>> findAllOverlappingPairs() {
        List<TimeInterval<T>> sorted = allIntervals();
        List<IntervalOverlapPair<T>> pairs = new ArrayList<>();
        int n = sorted.size();
        for (int i = 0; i < n; i++) {
            TimeInterval<T> a = sorted.get(i);
            for (int j = i + 1; j < n; j++) {
                TimeInterval<T> b = sorted.get(j);
                if (b.start() > a.end()) {
                    break;
                }
                if (a.overlaps(b.start(), b.end())) {
                    pairs.add(new IntervalOverlapPair<>(a, b));
                }
            }
        }
        return pairs;
    }

    /**
     * Computes maximum number of concurrently active half-open intervals in {@code O(N log N)}.
     */
    public int maxConcurrency() {
        if (size == 0) {
            return 0;
        }
        List<TimeInterval<T>> all = allIntervals();
        List<long[]> events = new ArrayList<>(all.size() * 2);
        for (TimeInterval<T> iv : all) {
            if (iv.isPoint()) {
                events.add(new long[]{iv.start(), 1});
                events.add(new long[]{iv.start(), 2}); // close after open for point
            } else {
                events.add(new long[]{iv.start(), 1}); // open
                events.add(new long[]{iv.end(), 0});   // close before open at same coordinate (half-open)
            }
        }
        events.sort(Comparator.comparingLong((long[] e) -> e[0]).thenComparingLong(e -> e[1]));
        int current = 0;
        int max = 0;
        for (long[] e : events) {
            if (e[1] == 1) {
                current++;
                if (current > max) {
                    max = current;
                }
            } else {
                current--;
            }
        }
        return max;
    }

    private void inOrder(Node<T> node, List<TimeInterval<T>> out) {
        if (node == null) {
            return;
        }
        inOrder(node.left, out);
        out.add(node.interval);
        inOrder(node.right, out);
    }

    private void searchOverlaps(Node<T> node, long qStart, long qEnd, List<TimeInterval<T>> result) {
        if (node == null) {
            return;
        }
        // Left subtree can overlap only if left.maxEnd >= qStart
        if (node.left != null && node.left.maxEnd >= qStart) {
            searchOverlaps(node.left, qStart, qEnd, result);
        }
        if (node.interval.overlaps(qStart, qEnd)) {
            result.add(node.interval);
        }
        // Right subtree has start >= node.interval.start; can overlap only if node.interval.start <= qEnd
        if (node.right != null && node.interval.start() <= qEnd) {
            searchOverlaps(node.right, qStart, qEnd, result);
        }
    }

    private boolean existsOverlap(Node<T> node, long qStart, long qEnd) {
        if (node == null) {
            return false;
        }
        if (node.interval.overlaps(qStart, qEnd)) {
            return true;
        }
        if (node.left != null && node.left.maxEnd >= qStart && existsOverlap(node.left, qStart, qEnd)) {
            return true;
        }
        return node.right != null && node.interval.start() <= qEnd && existsOverlap(node.right, qStart, qEnd);
    }

    private Node<T> insertNode(Node<T> node, TimeInterval<T> interval, long seq) {
        if (node == null) {
            return new Node<>(interval, seq);
        }
        int cmp = compareKey(interval, seq, node.interval, node.seq);
        if (cmp < 0) {
            node.left = insertNode(node.left, interval, seq);
        } else {
            node.right = insertNode(node.right, interval, seq);
        }
        updateMeta(node);
        return rebalance(node);
    }

    private static <T> int compareKey(TimeInterval<T> a, long seqA, TimeInterval<T> b, long seqB) {
        int c = Long.compare(a.start(), b.start());
        if (c != 0) return c;
        c = Long.compare(a.end(), b.end());
        if (c != 0) return c;
        return Long.compare(seqA, seqB);
    }

    private static <T> int height(Node<T> n) {
        return n == null ? 0 : n.height;
    }

    private static <T> void updateMeta(Node<T> n) {
        n.height = 1 + Math.max(height(n.left), height(n.right));
        long m = n.interval.end();
        if (n.left != null && n.left.maxEnd > m) {
            m = n.left.maxEnd;
        }
        if (n.right != null && n.right.maxEnd > m) {
            m = n.right.maxEnd;
        }
        n.maxEnd = m;
    }

    private static <T> int balanceFactor(Node<T> n) {
        return n == null ? 0 : height(n.left) - height(n.right);
    }

    private static <T> Node<T> rebalance(Node<T> node) {
        int bf = balanceFactor(node);
        if (bf > 1) {
            if (balanceFactor(node.left) < 0) {
                node.left = rotateLeft(node.left);
            }
            return rotateRight(node);
        }
        if (bf < -1) {
            if (balanceFactor(node.right) > 0) {
                node.right = rotateRight(node.right);
            }
            return rotateLeft(node);
        }
        return node;
    }

    private static <T> Node<T> rotateRight(Node<T> y) {
        Node<T> x = y.left;
        Node<T> t2 = x.right;
        x.right = y;
        y.left = t2;
        updateMeta(y);
        updateMeta(x);
        return x;
    }

    private static <T> Node<T> rotateLeft(Node<T> x) {
        Node<T> y = x.right;
        Node<T> t2 = y.left;
        y.left = x;
        x.right = t2;
        updateMeta(x);
        updateMeta(y);
        return y;
    }

    private static final class Node<T> {
        final TimeInterval<T> interval;
        final long seq;
        long maxEnd;
        int height;
        Node<T> left;
        Node<T> right;

        Node(TimeInterval<T> interval, long seq) {
            this.interval = interval;
            this.seq = seq;
            this.maxEnd = interval.end();
            this.height = 1;
        }
    }
}
