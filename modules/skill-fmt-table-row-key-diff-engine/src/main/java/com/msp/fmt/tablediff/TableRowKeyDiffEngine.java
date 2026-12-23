package com.msp.fmt.tablediff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Primary-key indexed tabular row diff engine identifying inserted, deleted, and column-level updated rows.
 */
public final class TableRowKeyDiffEngine {

    public record ColumnDelta(String column, String before, String after) {
    }

    public record UpdatedRow(String primaryKey, List<ColumnDelta> deltas) {
    }

    public record TableDiffReport(
            List<Map<String, String>> inserted,
            List<Map<String, String>> deleted,
            List<UpdatedRow> updated
    ) {
        public boolean hasChanges() {
            return !inserted.isEmpty() || !deleted.isEmpty() || !updated.isEmpty();
        }
    }

    private TableRowKeyDiffEngine() {
    }

    public static TableDiffReport diff(
            List<Map<String, String>> beforeRows,
            List<Map<String, String>> afterRows,
            String keyColumn
    ) {
        Objects.requireNonNull(beforeRows, "beforeRows must not be null");
        Objects.requireNonNull(afterRows, "afterRows must not be null");
        Objects.requireNonNull(keyColumn, "keyColumn must not be null");

        Map<String, Map<String, String>> beforeByKey = indexByKey(beforeRows, keyColumn);
        Map<String, Map<String, String>> afterByKey = indexByKey(afterRows, keyColumn);

        List<Map<String, String>> inserted = new ArrayList<>();
        List<Map<String, String>> deleted = new ArrayList<>();
        List<UpdatedRow> updated = new ArrayList<>();

        for (var e : afterByKey.entrySet()) {
            String pk = e.getKey();
            Map<String, String> afterRow = e.getValue();
            Map<String, String> beforeRow = beforeByKey.get(pk);
            if (beforeRow == null) {
                inserted.add(Collections.unmodifiableMap(afterRow));
            } else {
                Set<String> cols = new TreeSet<>();
                cols.addAll(beforeRow.keySet());
                cols.addAll(afterRow.keySet());
                List<ColumnDelta> deltas = new ArrayList<>();
                for (String col : cols) {
                    String bv = beforeRow.get(col);
                    String av = afterRow.get(col);
                    if (!Objects.equals(bv, av)) {
                        deltas.add(new ColumnDelta(col, bv, av));
                    }
                }
                if (!deltas.isEmpty()) {
                    updated.add(new UpdatedRow(pk, List.copyOf(deltas)));
                }
            }
        }
        for (var e : beforeByKey.entrySet()) {
            if (!afterByKey.containsKey(e.getKey())) {
                deleted.add(Collections.unmodifiableMap(e.getValue()));
            }
        }
        return new TableDiffReport(List.copyOf(inserted), List.copyOf(deleted), List.copyOf(updated));
    }

    private static Map<String, Map<String, String>> indexByKey(List<Map<String, String>> rows, String keyCol) {
        Map<String, Map<String, String>> map = new LinkedHashMap<>();
        for (Map<String, String> row : rows) {
            String key = row.get(keyCol);
            if (key == null) throw new IllegalArgumentException("Row missing key column: " + keyCol);
            map.put(key, row);
        }
        return map;
    }
}
