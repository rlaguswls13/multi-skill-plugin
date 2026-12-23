package com.msp.sql.mergeinto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fluent ANSI SQL {@code MERGE INTO} builder compatible with PostgreSQL 15+, Oracle, and SQL Server.
 */
public final class AnsiMergeIntoBuilder {

    private final String targetTable;
    private final String targetAlias;
    private String sourceExpr;
    private String sourceAlias = "s";
    private final List<String> joinKeys = new ArrayList<>();
    private final Map<String, String> updateAssignments = new LinkedHashMap<>();
    private final List<String> insertColumns = new ArrayList<>();
    private final List<String> insertValues = new ArrayList<>();

    public AnsiMergeIntoBuilder(String targetTable, String targetAlias) {
        this.targetTable = checkIdent(targetTable);
        this.targetAlias = checkIdent(targetAlias);
    }

    public AnsiMergeIntoBuilder usingTable(String sourceTable, String sourceAlias) {
        this.sourceExpr = checkIdent(sourceTable);
        this.sourceAlias = checkIdent(sourceAlias);
        return this;
    }

    public AnsiMergeIntoBuilder onKey(String column) {
        String c = checkIdent(column);
        joinKeys.add(targetAlias + "." + c + " = " + sourceAlias + "." + c);
        return this;
    }

    public AnsiMergeIntoBuilder whenMatchedUpdate(String targetCol, String sourceCol) {
        updateAssignments.put(checkIdent(targetCol), sourceAlias + "." + checkIdent(sourceCol));
        return this;
    }

    public AnsiMergeIntoBuilder whenNotMatchedInsert(String targetCol, String sourceCol) {
        insertColumns.add(checkIdent(targetCol));
        insertValues.add(sourceAlias + "." + checkIdent(sourceCol));
        return this;
    }

    public String build() {
        if (sourceExpr == null || joinKeys.isEmpty()) {
            throw new IllegalStateException("USING source and at least one ON key are required");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("MERGE INTO ").append(targetTable).append(' ').append(targetAlias)
                .append(" USING ").append(sourceExpr).append(' ').append(sourceAlias)
                .append(" ON (").append(String.join(" AND ", joinKeys)).append(')');
        if (!updateAssignments.isEmpty()) {
            sb.append(" WHEN MATCHED THEN UPDATE SET ");
            List<String> sets = updateAssignments.entrySet().stream()
                    .map(e -> e.getKey() + " = " + e.getValue()).toList();
            sb.append(String.join(", ", sets));
        }
        if (!insertColumns.isEmpty()) {
            sb.append(" WHEN NOT MATCHED THEN INSERT (")
                    .append(String.join(", ", insertColumns))
                    .append(") VALUES (")
                    .append(String.join(", ", insertValues))
                    .append(')');
        }
        return sb.toString();
    }

    private static String checkIdent(String id) {
        if (id == null || !id.matches("[A-Za-z_][A-Za-z0-9_.]*")) {
            throw new IllegalArgumentException("Invalid SQL identifier: " + id);
        }
        return id;
    }
}
