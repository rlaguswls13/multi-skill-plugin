package com.msp.sql.ddldiff;

import java.util.List;

/**
 * Immutable index specification within a {@link TableSnapshot}.
 */
public record IndexSpec(
        String name,
        List<String> columns,
        boolean unique
) {
    public IndexSpec {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Index name must not be blank");
        }
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("Index requires at least one column: " + name);
        }
        name = name.trim();
        columns = List.copyOf(columns);
    }

    public static IndexSpec of(String name, List<String> columns) {
        return new IndexSpec(name, columns, false);
    }

    public static IndexSpec unique(String name, List<String> columns) {
        return new IndexSpec(name, columns, true);
    }
}
