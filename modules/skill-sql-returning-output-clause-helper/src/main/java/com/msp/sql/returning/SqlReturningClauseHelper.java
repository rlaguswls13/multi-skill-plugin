package com.msp.sql.returning;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 dialect-aware RETURNING (PG/SQLite/Oracle) vs OUTPUT (MSSQL) INSERT/UPDATE clause builder.
 */
public final class SqlReturningClauseHelper {

    public enum Dialect { POSTGRESQL, SQLITE, ORACLE, MSSQL }

    private SqlReturningClauseHelper() {
    }

    public static String insertWithReturning(
            Dialect dialect, String table, List<String> columns, List<String> returnColumns) {
        Objects.requireNonNull(dialect, "dialect must not be null");
        requireIdentifier(table);
        if (columns == null || columns.isEmpty() || returnColumns == null || returnColumns.isEmpty()) {
            throw new IllegalArgumentException("columns and returnColumns must not be empty");
        }
        columns.forEach(SqlReturningClauseHelper::requireIdentifier);
        returnColumns.forEach(SqlReturningClauseHelper::requireIdentifier);

        String colList = String.join(", ", columns);
        String placeholders = String.join(", ", columns.stream().map(c -> "?").toList());
        return switch (dialect) {
            case POSTGRESQL, SQLITE -> "INSERT INTO " + table + " (" + colList + ") VALUES (" + placeholders
                    + ") RETURNING " + String.join(", ", returnColumns);
            case ORACLE -> "INSERT INTO " + table + " (" + colList + ") VALUES (" + placeholders
                    + ") RETURNING " + String.join(", ", returnColumns)
                    + " INTO " + String.join(", ", returnColumns.stream().map(c -> ":out_" + c).toList());
            case MSSQL -> "INSERT INTO " + table + " (" + colList + ") OUTPUT "
                    + String.join(", ", returnColumns.stream().map(c -> "INSERTED." + c).toList())
                    + " VALUES (" + placeholders + ")";
        };
    }

    public static String updateReturningSuffix(Dialect dialect, List<String> returnColumns) {
        returnColumns.forEach(SqlReturningClauseHelper::requireIdentifier);
        return switch (dialect) {
            case POSTGRESQL, SQLITE -> "RETURNING " + String.join(", ", returnColumns);
            case ORACLE -> "RETURNING " + String.join(", ", returnColumns)
                    + " INTO " + String.join(", ", returnColumns.stream().map(c -> ":out_" + c).toList());
            case MSSQL -> "OUTPUT " + String.join(", ", returnColumns.stream().map(c -> "INSERTED." + c).toList());
        };
    }

    private static void requireIdentifier(String ident) {
        if (ident == null || !ident.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Unsafe SQL identifier: " + ident);
        }
    }
}
