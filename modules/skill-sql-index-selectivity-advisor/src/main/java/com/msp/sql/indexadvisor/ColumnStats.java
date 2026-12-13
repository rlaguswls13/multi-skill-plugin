package com.msp.sql.indexadvisor;

/**
 * Cardinality and selectivity statistics for a table column.
 */
public record ColumnStats(
        String column,
        long distinctValues,
        long totalRows,
        double nullRatio
) {
    public ColumnStats {
        if (column == null || column.isBlank()) {
            throw new IllegalArgumentException("column must not be blank");
        }
        if (distinctValues < 0) {
            throw new IllegalArgumentException("distinctValues must be >= 0");
        }
        if (totalRows <= 0) {
            throw new IllegalArgumentException("totalRows must be > 0");
        }
        if (nullRatio < 0.0 || nullRatio > 1.0 || Double.isNaN(nullRatio)) {
            throw new IllegalArgumentException("nullRatio must be between 0.0 and 1.0");
        }
        column = column.trim();
    }

    public static ColumnStats of(String column, long distinctValues, long totalRows) {
        return new ColumnStats(column, distinctValues, totalRows, 0.0);
    }

    public static ColumnStats of(String column, long distinctValues, long totalRows, double nullRatio) {
        return new ColumnStats(column, distinctValues, totalRows, nullRatio);
    }

    /**
     * Effective selectivity in {@code [0.0, 1.0]} where {@code 1.0} means unique values.
     */
    public double selectivity() {
        double raw = Math.min(1.0, (double) distinctValues / (double) totalRows);
        return Math.max(0.0, raw * (1.0 - nullRatio));
    }
}
