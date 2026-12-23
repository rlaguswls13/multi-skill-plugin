package com.msp.sql.rowdiff;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 A/B SQL query result-set row-by-row parity comparator.
 */
public final class SqlResultRowDiffComparator {

    public record ColumnMismatch(Object rowKey, String column, Object expectedValue, Object actualValue) {
    }

    public record ParityReport(
            boolean identical,
            List<Object> missingKeys,
            List<Object> extraKeys,
            List<ColumnMismatch> mismatches) {
    }

    private SqlResultRowDiffComparator() {
    }

    public static ParityReport compare(
            List<Map<String, Object>> baselineRows,
            List<Map<String, Object>> candidateRows,
            String keyColumn) {
        Objects.requireNonNull(baselineRows, "baselineRows must not be null");
        Objects.requireNonNull(candidateRows, "candidateRows must not be null");
        Objects.requireNonNull(keyColumn, "keyColumn must not be null");

        Map<Object, Map<String, Object>> baseMap = indexByKey(baselineRows, keyColumn);
        Map<Object, Map<String, Object>> candMap = indexByKey(candidateRows, keyColumn);

        List<Object> missing = new ArrayList<>();
        List<Object> extra = new ArrayList<>();
        List<ColumnMismatch> mismatches = new ArrayList<>();

        for (Map.Entry<Object, Map<String, Object>> e : baseMap.entrySet()) {
            Object key = e.getKey();
            Map<String, Object> candRow = candMap.get(key);
            if (candRow == null) {
                missing.add(key);
                continue;
            }
            Set<String> cols = new LinkedHashSet<>(e.getValue().keySet());
            cols.addAll(candRow.keySet());
            for (String col : cols) {
                Object v1 = e.getValue().get(col);
                Object v2 = candRow.get(col);
                if (!Objects.equals(v1, v2)) {
                    mismatches.add(new ColumnMismatch(key, col, v1, v2));
                }
            }
        }
        for (Object key : candMap.keySet()) {
            if (!baseMap.containsKey(key)) {
                extra.add(key);
            }
        }
        boolean identical = missing.isEmpty() && extra.isEmpty() && mismatches.isEmpty();
        return new ParityReport(identical, List.copyOf(missing), List.copyOf(extra), List.copyOf(mismatches));
    }

    private static Map<Object, Map<String, Object>> indexByKey(List<Map<String, Object>> rows, String keyColumn) {
        Map<Object, Map<String, Object>> map = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            map.put(row.get(keyColumn), row);
        }
        return map;
    }
}
