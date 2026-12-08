package com.msp.sql.bulkupdate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Parameterized single-query bulk {@code UPDATE} builder using SQL {@code CASE ... WHEN ? THEN ? END}
 * expressions paired with {@code WHERE <id> IN (?, ...)}.
 *
 * <p>Avoids N+1 round-trip updates while keeping all values safely bound as {@code ?} placeholders
 * and strictly validating table/column identifiers against SQL injection.
 */
public final class SqlBulkUpdateCaseBuilder {

    private static final Pattern SAFE_IDENTIFIER =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");

    private final String tableName;
    private final String idColumn;
    private final Set<String> columns = new LinkedHashSet<>();
    private final Map<Object, Map<String, Object>> rowsById = new LinkedHashMap<>();

    private SqlBulkUpdateCaseBuilder(String tableName, String idColumn) {
        this.tableName = validateIdentifier(tableName, "tableName");
        this.idColumn = validateIdentifier(idColumn, "idColumn");
    }

    /**
     * Starts a fluent builder for the given table and primary/lookup key column.
     */
    public static SqlBulkUpdateCaseBuilder forTable(String tableName, String idColumn) {
        return new SqlBulkUpdateCaseBuilder(tableName, idColumn);
    }

    /**
     * Convenience factory for updating a single column across multiple rows in one query.
     *
     * @param tableName    target table name
     * @param idColumn     key column used in {@code CASE <id>} and {@code WHERE <id> IN (...)}
     * @param targetColumn column to update
     * @param idToValue    ordered map of {@code id -> newValue} ({@code null} values allowed; {@code null} keys rejected)
     * @return parameterized {@link BulkUpdateQuery}
     */
    public static BulkUpdateQuery buildSingleColumn(
            String tableName,
            String idColumn,
            String targetColumn,
            Map<?, ?> idToValue
    ) {
        Objects.requireNonNull(idToValue, "idToValue must not be null");
        SqlBulkUpdateCaseBuilder builder = forTable(tableName, idColumn).columns(targetColumn);
        for (Map.Entry<?, ?> entry : idToValue.entrySet()) {
            Map<String, Object> rowMap = new LinkedHashMap<>();
            rowMap.put(targetColumn, entry.getValue());
            builder.row(entry.getKey(), rowMap);
        }
        return builder.build();
    }

    /**
     * Declares columns to be updated (in deterministic order).
     */
    public SqlBulkUpdateCaseBuilder columns(String... targetColumns) {
        Objects.requireNonNull(targetColumns, "targetColumns must not be null");
        for (String col : targetColumns) {
            String validated = validateIdentifier(col, "column");
            if (validated.equalsIgnoreCase(idColumn)) {
                throw new IllegalArgumentException("target column must not equal idColumn: " + validated);
            }
            columns.add(validated);
        }
        return this;
    }

    /**
     * Adds a row update entry keyed by {@code id}.
     *
     * <p>If a row omits one of the declared columns, the generated {@code CASE} expression for that
     * column appends {@code ELSE <col>} so omitted rows preserve their existing database value.
     */
    public SqlBulkUpdateCaseBuilder row(Object id, Map<String, ?> columnValues) {
        if (id == null) {
            throw new IllegalArgumentException("row id must not be null");
        }
        Objects.requireNonNull(columnValues, "columnValues must not be null");
        if (columnValues.isEmpty()) {
            throw new IllegalArgumentException("columnValues must not be empty for id: " + id);
        }
        if (rowsById.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate row id: " + id);
        }

        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : columnValues.entrySet()) {
            String col = validateIdentifier(entry.getKey(), "column");
            if (col.equalsIgnoreCase(idColumn)) {
                throw new IllegalArgumentException("target column must not equal idColumn: " + col);
            }
            columns.add(col);
            copy.put(col, entry.getValue());
        }
        rowsById.put(id, copy);
        return this;
    }

    /**
     * Builds the parameterized bulk {@code UPDATE} SQL and ordered bind parameter list.
     */
    public BulkUpdateQuery build() {
        if (rowsById.isEmpty()) {
            throw new IllegalStateException("At least one row is required to build a bulk update query");
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException("At least one target column is required");
        }

        StringBuilder sql = new StringBuilder();
        List<Object> params = new ArrayList<>();
        List<String> effectiveColumns = new ArrayList<>();

        sql.append("UPDATE ").append(tableName).append(" SET ");

        boolean firstCol = true;
        for (String col : columns) {
            List<Map.Entry<Object, Object>> colEntries = new ArrayList<>();
            for (Map.Entry<Object, Map<String, Object>> rowEntry : rowsById.entrySet()) {
                if (rowEntry.getValue().containsKey(col)) {
                    colEntries.add(Map.entry(rowEntry.getKey(), wrapNullSafe(rowEntry.getValue().get(col))));
                }
            }
            if (colEntries.isEmpty()) {
                continue;
            }

            effectiveColumns.add(col);
            if (!firstCol) {
                sql.append(", ");
            }
            firstCol = false;

            sql.append(col).append(" = CASE ").append(idColumn);
            for (Map.Entry<Object, Object> pair : colEntries) {
                sql.append(" WHEN ? THEN ?");
                params.add(pair.getKey());
                params.add(unwrapNullSafe(pair.getValue()));
            }
            // If not all rows update this column, keep existing DB value for omitted rows
            if (colEntries.size() < rowsById.size()) {
                sql.append(" ELSE ").append(col);
            }
            sql.append(" END");
        }

        if (effectiveColumns.isEmpty()) {
            throw new IllegalStateException("No rows provided values for any declared columns");
        }

        sql.append(" WHERE ").append(idColumn).append(" IN (");
        boolean firstId = true;
        for (Object id : rowsById.keySet()) {
            if (!firstId) {
                sql.append(", ");
            }
            firstId = false;
            sql.append('?');
            params.add(id);
        }
        sql.append(')');

        return new BulkUpdateQuery(sql.toString(), params, rowsById.size(), effectiveColumns);
    }

    private static final Object NULL_SENTINEL = new Object();

    private static Object wrapNullSafe(Object val) {
        return val == null ? NULL_SENTINEL : val;
    }

    private static Object unwrapNullSafe(Object val) {
        return val == NULL_SENTINEL ? null : val;
    }

    private static String validateIdentifier(String identifier, String label) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException(label + " must not be null or blank");
        }
        String trimmed = identifier.trim();
        if (!SAFE_IDENTIFIER.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Invalid SQL identifier for " + label + ": " + identifier);
        }
        return trimmed;
    }
}
