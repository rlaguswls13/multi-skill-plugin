package com.msp.sql.ddldiff;

import java.util.Objects;

/**
 * Immutable column metadata within a {@link TableSnapshot}.
 */
public record ColumnSpec(
        String name,
        String dataType,
        boolean nullable,
        String defaultValue,
        boolean primaryKey
) {
    public ColumnSpec {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Column name must not be blank");
        }
        if (dataType == null || dataType.isBlank()) {
            throw new IllegalArgumentException("Column dataType must not be blank for column: " + name);
        }
        name = name.trim();
        dataType = dataType.trim();
        if (defaultValue != null && defaultValue.isBlank()) {
            defaultValue = null;
        } else if (defaultValue != null) {
            defaultValue = defaultValue.trim();
        }
        if (primaryKey) {
            nullable = false;
        }
    }

    public static ColumnSpec of(String name, String dataType) {
        return new ColumnSpec(name, dataType, true, null, false);
    }

    public static ColumnSpec notNull(String name, String dataType) {
        return new ColumnSpec(name, dataType, false, null, false);
    }

    public static ColumnSpec primaryKey(String name, String dataType) {
        return new ColumnSpec(name, dataType, false, null, true);
    }

    public static ColumnSpec withDefault(String name, String dataType, boolean nullable, String defaultValue) {
        return new ColumnSpec(name, dataType, nullable, defaultValue, false);
    }

    public boolean sameTypeAs(ColumnSpec other) {
        Objects.requireNonNull(other, "other must not be null");
        return normalizeType(this.dataType).equals(normalizeType(other.dataType));
    }

    public boolean sameDefaultAs(ColumnSpec other) {
        Objects.requireNonNull(other, "other must not be null");
        return Objects.equals(this.defaultValue, other.defaultValue);
    }

    private static String normalizeType(String type) {
        return type.trim().replaceAll("\\s+", " ").toUpperCase();
    }
}
