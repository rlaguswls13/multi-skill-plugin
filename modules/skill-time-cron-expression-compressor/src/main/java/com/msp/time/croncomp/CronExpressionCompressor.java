package com.msp.time.croncomp;

import java.util.*;

/**
 * Pure Java 21 cron field & 5-field cron expression compressor collapsing enumerated integers into ranges, steps, and wildcards.
 */
public final class CronExpressionCompressor {

    private CronExpressionCompressor() {}

    public static String compressField(Collection<Integer> values, int min, int max) {
        if (values == null || values.isEmpty()) throw new IllegalArgumentException("Values required");
        TreeSet<Integer> sorted = new TreeSet<>();
        for (int v : values) {
            if (v < min || v > max) throw new IllegalArgumentException("Value out of bounds: " + v);
            sorted.add(v);
        }
        int fullSize = max - min + 1;
        if (sorted.size() == fullSize) return "*";

        List<Integer> list = new ArrayList<>(sorted);
        if (list.size() >= 2 && list.get(0) == min) {
            int step = list.get(1) - list.get(0);
            boolean uniform = step > 1;
            if (uniform) {
                int expectedCount = ((max - min) / step) + 1;
                if (expectedCount == list.size()) {
                    for (int i = 0; i < list.size(); i++) {
                        if (list.get(i) != min + i * step) { uniform = false; break; }
                    }
                    if (uniform) return "*/" + step;
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < list.size()) {
            int start = list.get(i);
            int end = start;
            while (i + 1 < list.size() && list.get(i + 1) == end + 1) {
                end = list.get(++i);
            }
            if (sb.length() > 0) sb.append(',');
            if (end - start >= 2) sb.append(start).append('-').append(end);
            else if (end - start == 1) sb.append(start).append(',').append(end);
            else sb.append(start);
            i++;
        }
        return sb.toString();
    }

    public static String compressCron5(String cron5) {
        if (cron5 == null || cron5.isBlank()) throw new IllegalArgumentException("Cron expression required");
        String[] parts = cron5.trim().split("\\s+");
        if (parts.length != 5) throw new IllegalArgumentException("Expected 5-field cron expression");
        int[][] bounds = {{0, 59}, {0, 23}, {1, 31}, {1, 12}, {0, 6}};
        String[] out = new String[5];
        for (int i = 0; i < 5; i++) {
            out[i] = compressRawField(parts[i], bounds[i][0], bounds[i][1]);
        }
        return String.join(" ", out);
    }

    private static String compressRawField(String token, int min, int max) {
        if ("*".equals(token)) return "*";
        TreeSet<Integer> vals = new TreeSet<>();
        for (String seg : token.split(",")) {
            if (seg.contains("/")) {
                String[] sp = seg.split("/");
                int step = Integer.parseInt(sp[1]);
                int lo = min, hi = max;
                if (!"*".equals(sp[0])) {
                    if (sp[0].contains("-")) {
                        String[] r = sp[0].split("-");
                        lo = Integer.parseInt(r[0]); hi = Integer.parseInt(r[1]);
                    } else {
                        lo = Integer.parseInt(sp[0]);
                    }
                }
                for (int v = lo; v <= hi; v += step) vals.add(v);
            } else if (seg.contains("-")) {
                String[] r = seg.split("-");
                int lo = Integer.parseInt(r[0]), hi = Integer.parseInt(r[1]);
                for (int v = lo; v <= hi; v++) vals.add(v);
            } else {
                vals.add(Integer.parseInt(seg));
            }
        }
        return compressField(vals, min, max);
    }
}
