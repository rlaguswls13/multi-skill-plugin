package com.msp.sql.pivot;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Generates portable ANSI SQL conditional-aggregation crosstab ({@code SUM/COUNT(CASE WHEN ... END)})
 * queries from row-group columns, a pivot column, value categories, and an aggregate expression.
 */
public final class PivotCrosstabQueryBuilder {

    private static final Pattern SAFE_IDENT = Pattern.compile("^[A-Za-z_][A-Za-z0-9_.]*$");

    public enum Aggregate { SUM, COUNT, AVG, MAX, MIN }

    private PivotCrosstabQueryBuilder() {}

    public static String build(
            String table,
            List<String> groupByColumns,
            String pivotColumn,
            List<String> pivotValues,
            Aggregate aggregate,
            String valueColumn) {
        validateIdent(table, "table");
        validateIdent(pivotColumn, "pivotColumn");
        validateIdent(valueColumn, "valueColumn");
        Objects.requireNonNull(groupByColumns, "groupByColumns");
        Objects.requireNonNull(pivotValues, "pivotValues");
        Objects.requireNonNull(aggregate, "aggregate");
        if (groupByColumns.isEmpty()) throw new IllegalArgumentException("groupByColumns must not be empty");
        if (pivotValues.isEmpty()) throw new IllegalArgumentException("pivotValues must not be empty");

        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < groupByColumns.size(); i++) {
            String col = groupByColumns.get(i);
            validateIdent(col, "groupByColumn");
            if (i > 0) sql.append(", ");
            sql.append(col);
        }
        for (String val : pivotValues) {
            Objects.requireNonNull(val, "pivotValue");
            String alias = sanitizeAlias(val);
            String escapedVal = val.replace("'", "''");
            sql.append(", ")
               .append(aggregate.name())
               .append("(CASE WHEN ").append(pivotColumn).append(" = '").append(escapedVal)
               .append("' THEN ").append(valueColumn)
               .append(aggregate == Aggregate.SUM ? " ELSE 0 END)" : " END)")
               .append(" AS ").append(alias);
        }
        sql.append(" FROM ").append(table)
           .append(" GROUP BY ").append(String.join(", ", groupByColumns));
        return sql.toString();
    }

    private static void validateIdent(String ident, String label) {
        if (ident == null || !SAFE_IDENT.matcher(ident).matches()) {
            throw new IllegalArgumentException("Unsafe SQL identifier for " + label + ": " + ident);
        }
    }

    private static String sanitizeAlias(String val) {
        String cleaned = val.replaceAll("[^A-Za-z0-9_]", "_");
        if (cleaned.isEmpty() || Character.isDigit(cleaned.charAt(0))) cleaned = "p_" + cleaned;
        return cleaned.toLowerCase();
    }
}
