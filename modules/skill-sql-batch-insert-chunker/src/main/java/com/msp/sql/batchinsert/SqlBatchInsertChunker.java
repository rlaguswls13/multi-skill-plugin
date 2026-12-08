package com.msp.sql.batchinsert;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Splits large row collections into multi-row parameterized {@code INSERT INTO ... VALUES (?, ?), ...}
 * SQL chunks while strictly respecting both {@code maxBatchSize} and database {@code maxBindParameters} limits.
 */
public final class SqlBatchInsertChunker {

    /** Default max rows per multi-row INSERT chunk. */
    public static final int DEFAULT_MAX_BATCH_SIZE = 1_000;
    /** PostgreSQL / MySQL practical bind parameter ceiling (65,535). */
    public static final int MAX_BIND_PARAMS_POSTGRES_MYSQL = 65_535;
    /** Microsoft SQL Server hard RPC parameter limit (2,100). */
    public static final int MAX_BIND_PARAMS_MSSQL = 2_100;
    /** Legacy SQLite bind parameter limit (999). */
    public static final int MAX_BIND_PARAMS_SQLITE_LEGACY = 999;

    private static final Pattern TABLE_IDENTIFIER =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");
    private static final Pattern COLUMN_IDENTIFIER =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    private SqlBatchInsertChunker() {
    }

    /**
     * Chunks rows using {@link #DEFAULT_MAX_BATCH_SIZE} and {@link #MAX_BIND_PARAMS_POSTGRES_MYSQL}.
     */
    public static List<InsertChunk> chunk(
            String tableName,
            List<String> columns,
            List<? extends List<?>> rows
    ) {
        return chunk(tableName, columns, rows, DEFAULT_MAX_BATCH_SIZE, MAX_BIND_PARAMS_POSTGRES_MYSQL);
    }

    /**
     * Chunks a list of positional row value lists into parameterized multi-row {@code INSERT} statements.
     *
     * @param tableName         target table name (supports optional {@code schema.table})
     * @param columns           ordered column names
     * @param rows              list of rows; each row must match {@code columns.size()} (null cell values permitted)
     * @param maxBatchSize      maximum rows per INSERT statement (must be &gt;= 1)
     * @param maxBindParameters maximum {@code ?} bind parameters per INSERT statement (must be &gt;= {@code columns.size()})
     * @return immutable list of {@link InsertChunk} (empty list if {@code rows} is empty)
     */
    public static List<InsertChunk> chunk(
            String tableName,
            List<String> columns,
            List<? extends List<?>> rows,
            int maxBatchSize,
            int maxBindParameters
    ) {
        validateIdentifiers(tableName, columns);
        Objects.requireNonNull(rows, "rows must not be null");
        if (maxBatchSize < 1) {
            throw new IllegalArgumentException("maxBatchSize must be >= 1, got: " + maxBatchSize);
        }
        int colCount = columns.size();
        if (maxBindParameters < colCount) {
            throw new IllegalArgumentException(
                    "maxBindParameters (" + maxBindParameters + ") must be >= column count (" + colCount + ")");
        }

        if (rows.isEmpty()) {
            return List.of();
        }

        int effectiveRowsPerChunk = Math.min(maxBatchSize, maxBindParameters / colCount);
        String header = buildInsertHeader(tableName, columns);
        String rowTuple = buildRowPlaceholderTuple(colCount);

        List<InsertChunk> chunks = new ArrayList<>();
        int totalRows = rows.size();
        int chunkIndex = 0;

        for (int start = 0; start < totalRows; start += effectiveRowsPerChunk) {
            int end = Math.min(start + effectiveRowsPerChunk, totalRows);
            int chunkRowCount = end - start;

            StringBuilder sql = new StringBuilder(header.length() + chunkRowCount * (rowTuple.length() + 2));
            sql.append(header);

            List<Object> params = new ArrayList<>(chunkRowCount * colCount);
            for (int r = start; r < end; r++) {
                List<?> row = rows.get(r);
                if (row == null) {
                    throw new IllegalArgumentException("Row at index " + r + " must not be null");
                }
                if (row.size() != colCount) {
                    throw new IllegalArgumentException(
                            "Row at index " + r + " has " + row.size() + " values, expected " + colCount);
                }
                if (r > start) {
                    sql.append(", ");
                }
                sql.append(rowTuple);
                params.addAll(row);
            }

            chunks.add(new InsertChunk(chunkIndex++, sql.toString(), params, chunkRowCount));
        }

        return List.copyOf(chunks);
    }

    /**
     * Convenience overload accepting rows represented as {@code Map<String, Object>} keyed by column name.
     * Missing keys in a row map are bound as {@code null}.
     */
    public static List<InsertChunk> chunkMaps(
            String tableName,
            List<String> columns,
            List<? extends Map<String, ?>> rowMaps,
            int maxBatchSize,
            int maxBindParameters
    ) {
        Objects.requireNonNull(columns, "columns must not be null");
        Objects.requireNonNull(rowMaps, "rowMaps must not be null");

        List<List<Object>> positionalRows = new ArrayList<>(rowMaps.size());
        for (int i = 0; i < rowMaps.size(); i++) {
            Map<String, ?> map = rowMaps.get(i);
            if (map == null) {
                throw new IllegalArgumentException("Row map at index " + i + " must not be null");
            }
            List<Object> row = new ArrayList<>(columns.size());
            for (String col : columns) {
                row.add(map.get(col));
            }
            positionalRows.add(row);
        }
        return chunk(tableName, columns, positionalRows, maxBatchSize, maxBindParameters);
    }

    private static void validateIdentifiers(String tableName, List<String> columns) {
        if (tableName == null || !TABLE_IDENTIFIER.matcher(tableName).matches()) {
            throw new IllegalArgumentException("Invalid table identifier: " + tableName);
        }
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("columns must not be null or empty");
        }
        Set<String> seen = new HashSet<>();
        for (String col : columns) {
            if (col == null || !COLUMN_IDENTIFIER.matcher(col).matches()) {
                throw new IllegalArgumentException("Invalid column identifier: " + col);
            }
            if (!seen.add(col)) {
                throw new IllegalArgumentException("Duplicate column name: " + col);
            }
        }
    }

    private static String buildInsertHeader(String tableName, List<String> columns) {
        return "INSERT INTO " + tableName + " (" + String.join(", ", columns) + ") VALUES ";
    }

    private static String buildRowPlaceholderTuple(int colCount) {
        StringBuilder sb = new StringBuilder(colCount * 3 + 2);
        sb.append('(');
        for (int i = 0; i < colCount; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append('?');
        }
        sb.append(')');
        return sb.toString();
    }
}
