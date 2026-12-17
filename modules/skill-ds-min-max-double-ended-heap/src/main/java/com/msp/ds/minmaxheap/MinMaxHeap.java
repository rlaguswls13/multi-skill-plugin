package com.msp.ds.minmaxheap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java Double-Ended Min-Max Heap (Atkinson et al., 1986).
 * Supports O(1) {@link #peekMin()} and {@link #peekMax()}, and O(log n) {@link #offer(Comparable)},
 * {@link #pollMin()}, and {@link #pollMax()}.
 */
public final class MinMaxHeap<T extends Comparable<T>> {

    private final List<T> heap = new ArrayList<>();

    public void offer(T value) {
        Objects.requireNonNull(value, "value");
        heap.add(value);
        pushUp(heap.size() - 1);
    }

    public Optional<T> peekMin() {
        return heap.isEmpty() ? Optional.empty() : Optional.of(heap.get(0));
    }

    public Optional<T> peekMax() {
        int idx = maxIndex();
        return idx < 0 ? Optional.empty() : Optional.of(heap.get(idx));
    }

    public Optional<T> pollMin() {
        if (heap.isEmpty()) return Optional.empty();
        T min = heap.get(0);
        T last = heap.remove(heap.size() - 1);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            pushDown(0);
        }
        return Optional.of(min);
    }

    public Optional<T> pollMax() {
        int idx = maxIndex();
        if (idx < 0) return Optional.empty();
        T max = heap.get(idx);
        T last = heap.remove(heap.size() - 1);
        if (idx < heap.size()) {
            heap.set(idx, last);
            pushDown(idx);
        }
        return Optional.of(max);
    }

    public int size() { return heap.size(); }
    public boolean isEmpty() { return heap.isEmpty(); }

    private int maxIndex() {
        int n = heap.size();
        if (n == 0) return -1;
        if (n == 1) return 0;
        if (n == 2) return 1;
        return heap.get(1).compareTo(heap.get(2)) >= 0 ? 1 : 2;
    }

    private static boolean isMinLevel(int i) {
        return (Integer.numberOfLeadingZeros(i + 1) & 1) != 0; // floor(log2(i+1)) even -> leadingZeros odd
    }

    private void pushUp(int i) {
        if (i == 0) return;
        int parent = (i - 1) >>> 1;
        if (isMinLevel(i)) {
            if (heap.get(i).compareTo(heap.get(parent)) > 0) {
                swap(i, parent);
                pushUpMax(parent);
            } else {
                pushUpMin(i);
            }
        } else {
            if (heap.get(i).compareTo(heap.get(parent)) < 0) {
                swap(i, parent);
                pushUpMin(parent);
            } else {
                pushUpMax(i);
            }
        }
    }

    private void pushUpMin(int i) {
        while (i >= 3) {
            int gp = (((i - 1) >>> 1) - 1) >>> 1;
            if (heap.get(i).compareTo(heap.get(gp)) < 0) {
                swap(i, gp);
                i = gp;
            } else break;
        }
    }

    private void pushUpMax(int i) {
        while (i >= 3) {
            int gp = (((i - 1) >>> 1) - 1) >>> 1;
            if (heap.get(i).compareTo(heap.get(gp)) > 0) {
                swap(i, gp);
                i = gp;
            } else break;
        }
    }

    private void pushDown(int i) {
        if (isMinLevel(i)) pushDownMin(i);
        else pushDownMax(i);
    }

    private void pushDownMin(int i) {
        while (2 * i + 1 < heap.size()) {
            int m = smallestChildOrGrandchild(i);
            boolean isGrandchild = m > 2 * i + 2;
            if (heap.get(m).compareTo(heap.get(i)) < 0) {
                swap(m, i);
                if (isGrandchild) {
                    int parent = (m - 1) >>> 1;
                    if (heap.get(m).compareTo(heap.get(parent)) > 0) {
                        swap(m, parent);
                    }
                    i = m;
                } else {
                    break;
                }
            } else break;
        }
    }

    private void pushDownMax(int i) {
        while (2 * i + 1 < heap.size()) {
            int m = largestChildOrGrandchild(i);
            boolean isGrandchild = m > 2 * i + 2;
            if (heap.get(m).compareTo(heap.get(i)) > 0) {
                swap(m, i);
                if (isGrandchild) {
                    int parent = (m - 1) >>> 1;
                    if (heap.get(m).compareTo(heap.get(parent)) < 0) {
                        swap(m, parent);
                    }
                    i = m;
                } else {
                    break;
                }
            } else break;
        }
    }

    private int smallestChildOrGrandchild(int i) {
        int n = heap.size();
        int best = 2 * i + 1;
        int[] candidates = {2 * i + 2, 4 * i + 3, 4 * i + 4, 4 * i + 5, 4 * i + 6};
        for (int c : candidates) {
            if (c < n && heap.get(c).compareTo(heap.get(best)) < 0) best = c;
        }
        return best;
    }

    private int largestChildOrGrandchild(int i) {
        int n = heap.size();
        int best = 2 * i + 1;
        int[] candidates = {2 * i + 2, 4 * i + 3, 4 * i + 4, 4 * i + 5, 4 * i + 6};
        for (int c : candidates) {
            if (c < n && heap.get(c).compareTo(heap.get(best)) > 0) best = c;
        }
        return best;
    }

    private void swap(int a, int b) {
        T tmp = heap.get(a);
        heap.set(a, heap.get(b));
        heap.set(b, tmp);
    }
}
