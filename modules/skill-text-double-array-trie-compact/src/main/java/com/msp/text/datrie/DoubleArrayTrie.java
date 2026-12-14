package com.msp.text.datrie;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Compact Double-Array Trie ({@code base[]} / {@code check[]}) supporting O(L) exact lookup
 * and common prefix search (Pure Java 21).
 */
public final class DoubleArrayTrie {

    private final int[] base;
    private final int[] check;
    private final int size;

    private DoubleArrayTrie(int[] base, int[] check, int size) {
        this.base = base;
        this.check = check;
        this.size = size;
    }

    public static DoubleArrayTrie build(List<String> words) {
        Objects.requireNonNull(words, "words");
        List<String> sorted = words.stream()
                .filter(w -> w != null && !w.isEmpty())
                .distinct()
                .sorted()
                .toList();
        Builder b = new Builder(sorted);
        return b.build();
    }

    public int exactMatch(String key) {
        Objects.requireNonNull(key, "key");
        int s = 0;
        for (int i = 0; i < key.length(); i++) {
            int c = key.charAt(i) + 1;
            int next = base[s] + c;
            if (next < 0 || next >= check.length || check[next] != s) {
                return -1;
            }
            s = next;
        }
        int term = base[s];
        if (term >= 0 && term < check.length && check[term] == s && base[term] < 0) {
            return -base[term] - 1;
        }
        return -1;
    }

    public boolean contains(String key) {
        return exactMatch(key) >= 0;
    }

    public List<String> commonPrefixSearch(String text) {
        Objects.requireNonNull(text, "text");
        List<String> matches = new ArrayList<>();
        int s = 0;
        for (int i = 0; i < text.length(); i++) {
            int c = text.charAt(i) + 1;
            int next = base[s] + c;
            if (next < 0 || next >= check.length || check[next] != s) {
                break;
            }
            s = next;
            int term = base[s];
            if (term >= 0 && term < check.length && check[term] == s && base[term] < 0) {
                matches.add(text.substring(0, i + 1));
            }
        }
        return List.copyOf(matches);
    }

    public int size() {
        return size;
    }

    private static final class Builder {
        private final List<String> words;
        private int[] base = new int[1024];
        private int[] check = new int[1024];
        private boolean[] used = new boolean[1024];
        private int maxIndex = 0;

        Builder(List<String> words) {
            this.words = words;
            Arrays.fill(check, -1);
            used[0] = true;
        }

        DoubleArrayTrie build() {
            if (!words.isEmpty()) {
                insert(0, 0, words.size(), 0);
            }
            int len = maxIndex + 2;
            return new DoubleArrayTrie(Arrays.copyOf(base, len), Arrays.copyOf(check, len), words.size());
        }

        private void insert(int parentState, int left, int right, int depth) {
            Map<Integer, int[]> children = new TreeMap<>();
            int i = left;
            while (i < right) {
                String w = words.get(i);
                int code = depth == w.length() ? 0 : (w.charAt(depth) + 1);
                int start = i++;
                while (i < right) {
                    String nextW = words.get(i);
                    int nextCode = depth == nextW.length() ? 0 : (nextW.charAt(depth) + 1);
                    if (nextCode != code) break;
                    i++;
                }
                children.put(code, new int[]{start, i});
            }

            List<Integer> codes = new ArrayList<>(children.keySet());
            int firstCode = codes.get(0);
            int begin = Math.max(1, 1 - firstCode);

            outer:
            while (true) {
                int maxPos = begin + codes.get(codes.size() - 1);
                ensureCapacity(maxPos + 1);
                if (used[begin]) {
                    begin++;
                    continue;
                }
                for (int code : codes) {
                    int pos = begin + code;
                    if (check[pos] != -1) {
                        begin++;
                        continue outer;
                    }
                }
                break;
            }

            used[begin] = true;
            base[parentState] = begin;
            for (int code : codes) {
                int pos = begin + code;
                check[pos] = parentState;
                if (pos > maxIndex) maxIndex = pos;
            }
            for (Map.Entry<Integer, int[]> e : children.entrySet()) {
                int code = e.getKey();
                int[] range = e.getValue();
                int pos = begin + code;
                if (code == 0) {
                    base[pos] = -(range[0] + 1);
                } else {
                    insert(pos, range[0], range[1], depth + 1);
                }
            }
        }

        private void ensureCapacity(int minCap) {
            if (minCap <= base.length) return;
            int newCap = base.length;
            while (newCap < minCap) newCap *= 2;
            int oldLen = base.length;
            base = Arrays.copyOf(base, newCap);
            check = Arrays.copyOf(check, newCap);
            Arrays.fill(check, oldLen, newCap, -1);
            used = Arrays.copyOf(used, newCap);
        }
    }
}
