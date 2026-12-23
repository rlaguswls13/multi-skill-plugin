package com.msp.fmt.mapdiff;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Deep recursive nested Map diff reporter emitting Added, Removed, and Changed entries with dotted paths.
 */
public final class StructuredMapDiffReport {

    public enum ChangeType { ADDED, REMOVED, CHANGED }

    public record DiffEntry(String path, ChangeType type, Object before, Object after) {
    }

    public record DiffReport(List<DiffEntry> entries) {
        public boolean hasDifferences() {
            return !entries.isEmpty();
        }
    }

    private StructuredMapDiffReport() {
    }

    public static DiffReport diff(Map<String, ?> before, Map<String, ?> after) {
        Objects.requireNonNull(before, "before must not be null");
        Objects.requireNonNull(after, "after must not be null");
        List<DiffEntry> entries = new ArrayList<>();
        compareMaps("", before, after, entries);
        return new DiffReport(List.copyOf(entries));
    }

    @SuppressWarnings("unchecked")
    private static void compareMaps(String prefix, Map<?, ?> left, Map<?, ?> right, List<DiffEntry> out) {
        TreeSet<String> allKeys = new TreeSet<>();
        left.keySet().forEach(k -> allKeys.add(String.valueOf(k)));
        right.keySet().forEach(k -> allKeys.add(String.valueOf(k)));

        for (String key : allKeys) {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            boolean inLeft = left.containsKey(key);
            boolean inRight = right.containsKey(key);
            if (!inLeft && inRight) {
                out.add(new DiffEntry(path, ChangeType.ADDED, null, right.get(key)));
            } else if (inLeft && !inRight) {
                out.add(new DiffEntry(path, ChangeType.REMOVED, left.get(key), null));
            } else {
                Object lv = left.get(key);
                Object rv = right.get(key);
                if (lv instanceof Map<?, ?> lm && rv instanceof Map<?, ?> rm) {
                    compareMaps(path, lm, rm, out);
                } else if (!Objects.equals(lv, rv)) {
                    out.add(new DiffEntry(path, ChangeType.CHANGED, lv, rv));
                }
            }
        }
    }
}
