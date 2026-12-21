package com.msp.test.deepdiff;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java Recursive Deep Object / Map / List Diff Asserter.
 * Produces structured path-based diffs (e.g., {@code $.items[1].price}) with optional ignored field names.
 */
public final class DeepObjectDiffAsserter {

    public record DiffEntry(String path, Object expected, Object actual) {
        @Override
        public String toString() {
            return path + ": expected=" + expected + ", actual=" + actual;
        }
    }

    private DeepObjectDiffAsserter() {
    }

    public static List<DiffEntry> diff(Object expected, Object actual) {
        return diff(expected, actual, Set.of());
    }

    public static List<DiffEntry> diff(Object expected, Object actual, Set<String> ignoredKeys) {
        Set<String> ignore = ignoredKeys == null ? Set.of() : ignoredKeys;
        List<DiffEntry> diffs = new ArrayList<>();
        compare("$", expected, actual, ignore, diffs);
        return List.copyOf(diffs);
    }

    public static void assertDeepEquals(Object expected, Object actual, Set<String> ignoredKeys) {
        List<DiffEntry> diffs = diff(expected, actual, ignoredKeys);
        if (!diffs.isEmpty()) {
            StringBuilder sb = new StringBuilder("Deep object mismatch:\n");
            for (DiffEntry d : diffs) sb.append("  ").append(d).append('\n');
            throw new AssertionError(sb.toString());
        }
    }

    private static void compare(String path, Object exp, Object act, Set<String> ignore, List<DiffEntry> diffs) {
        if (Objects.equals(exp, act)) return;
        if (exp == null || act == null) {
            diffs.add(new DiffEntry(path, exp, act));
            return;
        }
        if (exp instanceof Map<?, ?> em && act instanceof Map<?, ?> am) {
            for (var e : em.entrySet()) {
                String k = String.valueOf(e.getKey());
                if (ignore.contains(k)) continue;
                if (!am.containsKey(e.getKey())) {
                    diffs.add(new DiffEntry(path + "." + k, e.getValue(), "<missing>"));
                } else {
                    compare(path + "." + k, e.getValue(), am.get(e.getKey()), ignore, diffs);
                }
            }
            for (var e : am.entrySet()) {
                String k = String.valueOf(e.getKey());
                if (ignore.contains(k)) continue;
                if (!em.containsKey(e.getKey())) {
                    diffs.add(new DiffEntry(path + "." + k, "<missing>", e.getValue()));
                }
            }
            return;
        }
        if (exp instanceof List<?> el && act instanceof List<?> al) {
            int max = Math.max(el.size(), al.size());
            for (int i = 0; i < max; i++) {
                if (i >= el.size()) diffs.add(new DiffEntry(path + "[" + i + "]", "<missing>", al.get(i)));
                else if (i >= al.size()) diffs.add(new DiffEntry(path + "[" + i + "]", el.get(i), "<missing>"));
                else compare(path + "[" + i + "]", el.get(i), al.get(i), ignore, diffs);
            }
            return;
        }
        diffs.add(new DiffEntry(path, exp, act));
    }
}
