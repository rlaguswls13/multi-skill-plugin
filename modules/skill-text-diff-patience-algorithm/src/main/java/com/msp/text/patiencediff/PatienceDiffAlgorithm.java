package com.msp.text.patiencediff;

import java.util.*;

/**
 * Pure Java 21 Patience Diff algorithm anchoring on unique common lines via Longest Increasing Subsequence (LIS).
 */
public final class PatienceDiffAlgorithm {

    public enum Op { EQUAL, DELETE, INSERT }
    public record DiffLine(Op op, String line) {}

    private PatienceDiffAlgorithm() {}

    public static List<DiffLine> diff(List<String> a, List<String> b) {
        List<DiffLine> out = new ArrayList<>();
        diffRange(a, 0, a.size(), b, 0, b.size(), out);
        return out;
    }

    private static void diffRange(List<String> a, int aLo, int aHi, List<String> b, int bLo, int bHi, List<DiffLine> out) {
        // Trim common prefix
        while (aLo < aHi && bLo < bHi && a.get(aLo).equals(b.get(bLo))) {
            out.add(new DiffLine(Op.EQUAL, a.get(aLo)));
            aLo++; bLo++;
        }
        // Trim common suffix
        Deque<String> suffix = new ArrayDeque<>();
        while (aHi > aLo && bHi > bLo && a.get(aHi - 1).equals(b.get(bHi - 1))) {
            suffix.addFirst(a.get(aHi - 1));
            aHi--; bHi--;
        }

        if (aLo == aHi) {
            for (int j = bLo; j < bHi; j++) out.add(new DiffLine(Op.INSERT, b.get(j)));
        } else if (bLo == bHi) {
            for (int i = aLo; i < aHi; i++) out.add(new DiffLine(Op.DELETE, a.get(i)));
        } else {
            List<int[]> anchors = uniqueCommonLis(a, aLo, aHi, b, bLo, bHi);
            if (anchors.isEmpty()) {
                for (int i = aLo; i < aHi; i++) out.add(new DiffLine(Op.DELETE, a.get(i)));
                for (int j = bLo; j < bHi; j++) out.add(new DiffLine(Op.INSERT, b.get(j)));
            } else {
                int curA = aLo, curB = bLo;
                for (int[] anchor : anchors) {
                    diffRange(a, curA, anchor[0], b, curB, anchor[1], out);
                    out.add(new DiffLine(Op.EQUAL, a.get(anchor[0])));
                    curA = anchor[0] + 1;
                    curB = anchor[1] + 1;
                }
                diffRange(a, curA, aHi, b, curB, bHi, out);
            }
        }
        for (String s : suffix) out.add(new DiffLine(Op.EQUAL, s));
    }

    private static List<int[]> uniqueCommonLis(List<String> a, int aLo, int aHi, List<String> b, int bLo, int bHi) {
        Map<String, Integer> countA = new HashMap<>(), posA = new HashMap<>();
        for (int i = aLo; i < aHi; i++) {
            String s = a.get(i);
            countA.merge(s, 1, Integer::sum);
            posA.put(s, i);
        }
        Map<String, Integer> countB = new HashMap<>(), posB = new HashMap<>();
        for (int j = bLo; j < bHi; j++) {
            String s = b.get(j);
            countB.merge(s, 1, Integer::sum);
            posB.put(s, j);
        }
        List<int[]> pairs = new ArrayList<>();
        for (int i = aLo; i < aHi; i++) {
            String s = a.get(i);
            if (countA.get(s) == 1 && countB.getOrDefault(s, 0) == 1) {
                pairs.add(new int[]{i, posB.get(s)});
            }
        }
        if (pairs.isEmpty()) return List.of();
        // LIS by b-index
        int n = pairs.size();
        int[] tails = new int[n];
        int[] tailIdx = new int[n];
        int[] prev = new int[n];
        Arrays.fill(prev, -1);
        int len = 0;
        for (int i = 0; i < n; i++) {
            int val = pairs.get(i)[1];
            int p = Arrays.binarySearch(tails, 0, len, val);
            if (p < 0) p = -(p + 1);
            tails[p] = val;
            tailIdx[p] = i;
            if (p > 0) prev[i] = tailIdx[p - 1];
            if (p == len) len++;
        }
        List<int[]> lis = new ArrayList<>(len);
        for (int k = tailIdx[len - 1]; k != -1; k = prev[k]) {
            lis.add(pairs.get(k));
        }
        Collections.reverse(lis);
        return lis;
    }
}
