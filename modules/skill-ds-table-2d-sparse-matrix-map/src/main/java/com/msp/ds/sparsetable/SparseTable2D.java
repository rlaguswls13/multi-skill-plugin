package com.msp.ds.sparsetable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Memory-efficient 2D sparse table mapping {@code (rowKey, colKey) -> value} with O(1) cell lookup,
 * row slicing, and column slicing.
 */
public final class SparseTable2D<R, C, V> {

    private final Map<R, Map<C, V>> rows = new LinkedHashMap<>();
    private int cellCount = 0;

    public V put(R rowKey, C colKey, V value) {
        Objects.requireNonNull(rowKey, "rowKey cannot be null");
        Objects.requireNonNull(colKey, "colKey cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
        Map<C, V> row = rows.computeIfAbsent(rowKey, ignored -> new LinkedHashMap<>());
        V prev = row.put(colKey, value);
        if (prev == null) {
            cellCount++;
        }
        return prev;
    }

    public V get(R rowKey, C colKey) {
        Map<C, V> row = rows.get(rowKey);
        return row == null ? null : row.get(colKey);
    }

    public V remove(R rowKey, C colKey) {
        Map<C, V> row = rows.get(rowKey);
        if (row == null) return null;
        V prev = row.remove(colKey);
        if (prev != null) {
            cellCount--;
            if (row.isEmpty()) {
                rows.remove(rowKey);
            }
        }
        return prev;
    }

    public Map<C, V> row(R rowKey) {
        Map<C, V> row = rows.get(rowKey);
        return row == null ? Map.of() : Collections.unmodifiableMap(row);
    }

    public Map<R, V> column(C colKey) {
        Map<R, V> col = new LinkedHashMap<>();
        for (var e : rows.entrySet()) {
            V val = e.getValue().get(colKey);
            if (val != null) {
                col.put(e.getKey(), val);
            }
        }
        return Collections.unmodifiableMap(col);
    }

    public Set<R> rowKeySet() {
        return Collections.unmodifiableSet(rows.keySet());
    }

    public int cellCount() {
        return cellCount;
    }
}
