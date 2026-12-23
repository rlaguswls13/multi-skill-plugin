package com.msp.sql.seedgen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntFunction;

/**
 * Generates deterministic multi-row INSERT INTO ... VALUES (...) seed SQL fixtures from a schema definition.
 */
public final class SqlSeedFixtureGenerator {

    private final String tableName;
    private final Map<String, IntFunction<Object>> columns = new LinkedHashMap<>();

    public SqlSeedFixtureGenerator(String tableName) {
        this.tableName = Objects.requireNonNull(tableName, "tableName must not be null");
    }

    public SqlSeedFixtureGenerator column(String name, IntFunction<Object> generator) {
        columns.put(Objects.requireNonNull(name), Objects.requireNonNull(generator));
        return this;
    }

    public String generateInsertSql(int rowCount) {
        if (rowCount <= 0) {
            throw new IllegalArgumentException("rowCount must be > 0");
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException("At least one column must be configured");
        }
        List<String> colNames = List.copyOf(columns.keySet());
        StringBuilder sb = new StringBuilder();
        sb.append("INSERT INTO ").append(tableName).append(" (")
                .append(String.join(", ", colNames)).append(") VALUES\n");
        for (int row = 1; row <= rowCount; row++) {
            sb.append("  (");
            for (int c = 0; c < colNames.size(); c++) {
                if (c > 0) sb.append(", ");
                Object val = columns.get(colNames.get(c)).apply(row);
                sb.append(formatLiteral(val));
            }
            sb.append(row < rowCount ? "),\n" : ");\n");
        }
        return sb.toString();
    }

    private static String formatLiteral(Object val) {
        if (val == null) return "NULL";
        if (val instanceof Number || val instanceof Boolean) return val.toString();
        return "'" + val.toString().replace("'", "''") + "'";
    }
}
