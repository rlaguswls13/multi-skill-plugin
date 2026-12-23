package com.msp.ds.timsort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 stable natural-run TimSort-style sorter optimized for partially sorted data.
 */
public final class RunOptimizedTimSorter {

    private static final int MIN_RUN = 32;

    private RunOptimizedTimSorter() {
    }

    public static <T> void sort(T[] array, Comparator<? super T> comparator) {
        Objects.requireNonNull(array, "array must not be null");
        Objects.requireNonNull(comparator, "comparator must not be null");
        int n = array.length;
        if (n < 2) {
            return;
        }
        List<int[]> runs = new ArrayList<>();
        int lo = 0;
        while (lo < n) {
            int runEnd = countRunAndMakeAscending(array, lo, n, comparator);
            int runLen = runEnd - lo;
            if (runLen < MIN_RUN) {
                int forceEnd = Math.min(lo + MIN_RUN, n);
                binaryInsertionSort(array, lo, forceEnd, runEnd, comparator);
                runEnd = forceEnd;
            }
            runs.add(new int[]{lo, runEnd});
            lo = runEnd;
        }
        @SuppressWarnings("unchecked")
        T[] aux = (T[]) new Object[n];
        while (runs.size() > 1) {
            List<int[]> next = new ArrayList<>();
            for (int i = 0; i < runs.size(); i += 2) {
                if (i + 1 < runs.size()) {
                    int[] r1 = runs.get(i);
                    int[] r2 = runs.get(i + 1);
                    merge(array, aux, r1[0], r1[1], r2[1], comparator);
                    next.add(new int[]{r1[0], r2[1]});
                } else {
                    next.add(runs.get(i));
                }
            }
            runs = next;
        }
    }

    public static <T> List<T> sortedCopy(List<T> input, Comparator<? super T> comparator) {
        @SuppressWarnings("unchecked")
        T[] arr = (T[]) input.toArray();
        sort(arr, comparator);
        return List.of(arr);
    }

    private static <T> int countRunAndMakeAscending(T[] a, int lo, int hi, Comparator<? super T> c) {
        int runHi = lo + 1;
        if (runHi == hi) {
            return hi;
        }
        if (c.compare(a[runHi++], a[lo]) < 0) {
            while (runHi < hi && c.compare(a[runHi], a[runHi - 1]) < 0) {
                runHi++;
            }
            reverse(a, lo, runHi - 1);
        } else {
            while (runHi < hi && c.compare(a[runHi], a[runHi - 1]) >= 0) {
                runHi++;
            }
        }
        return runHi;
    }

    private static <T> void reverse(T[] a, int lo, int hi) {
        while (lo < hi) {
            T t = a[lo];
            a[lo++] = a[hi];
            a[hi--] = t;
        }
    }

    private static <T> void binaryInsertionSort(T[] a, int lo, int hi, int start, Comparator<? super T> c) {
        for (int i = start; i < hi; i++) {
            T pivot = a[i];
            int left = lo;
            int right = i;
            while (left < right) {
                int mid = (left + right) >>> 1;
                if (c.compare(pivot, a[mid]) < 0) {
                    right = mid;
                } else {
                    left = mid + 1;
                }
            }
            System.arraycopy(a, left, a, left + 1, i - left);
            a[left] = pivot;
        }
    }

    private static <T> void merge(T[] a, T[] aux, int lo, int mid, int hi, Comparator<? super T> c) {
        System.arraycopy(a, lo, aux, lo, hi - lo);
        int i = lo, j = mid, k = lo;
        while (i < mid && j < hi) {
            if (c.compare(aux[i], aux[j]) <= 0) {
                a[k++] = aux[i++];
            } else {
                a[k++] = aux[j++];
            }
        }
        while (i < mid) a[k++] = aux[i++];
        while (j < hi) a[k++] = aux[j++];
    }
}
