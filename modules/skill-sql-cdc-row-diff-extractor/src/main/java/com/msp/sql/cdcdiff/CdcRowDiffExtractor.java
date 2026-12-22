package com.msp.sql.cdcdiff;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Compares {@code before} and {@code after} row maps to classify Change Data Capture (CDC)
 * operations ({@code INSERT}, {@code UPDATE}, {@code DELETE}, {@code NOOP}) and extract
 * per-column deltas while supporting ignored audit columns.
 */
public final class CdcRowDiffExtractor {

    public enum Operation { INSERT, UPDATE, DELETE, NOOP }

    public record FieldChange(String column, Object before, Object after) {}

    public record RowDiff(Operation operation, List<FieldChange> changes) {
        public boolean hasChanges() {
            return !changes.isEmpty();
        }
    }

    private CdcRowDiffExtractor() {}

    public static RowDiff diff(Map<String, ?> before, Map<String, ?> after) {
        return diff(before, after, Set.of());
    }

    public static RowDiff diff(Map<String, ?> before, Map<String, ?> after, Set<String> ignoredColumns) {
        Set<String> ignored = ignoredColumns == null ? Set.of() : ignoredColumns;
        if (before == null && after == null) {
            return new RowDiff(Operation.NOOP, List.of());
        }
        if (before == null) {
            List<FieldChange> changes = new ArrayList<>();
            for (Map.Entry<String, ?> e : after.entrySet()) {
                if (!ignored.contains(e.getKey())) {
                    changes.add(new FieldChange(e.getKey(), null, e.getValue()));
                }
            }
            return new RowDiff(Operation.INSERT, List.copyOf(changes));
        }
        if (after == null) {
            List<FieldChange> changes = new ArrayList<>();
            for (Map.Entry<String, ?> e : before.entrySet()) {
                if (!ignored.contains(e.getKey())) {
                    changes.add(new FieldChange(e.getKey(), e.getValue(), null));
                }
            }
            return new RowDiff(Operation.DELETE, List.copyOf(changes));
        }

        Set<String> keys = new LinkedHashSet<>();
        keys.addAll(before.keySet());
        keys.addAll(after.keySet());
        List<FieldChange> changes = new ArrayList<>();
        for (String col : keys) {
            if (ignored.contains(col)) {
                continue;
            }
            Object b = before.get(col);
            Object a = after.get(col);
            if (!Objects.equals(b, a)) {
                changes.add(new FieldChange(col, b, a));
            }
        }
        return new RowDiff(changes.isEmpty() ? Operation.NOOP : Operation.UPDATE, List.copyOf(changes));
    }
}
