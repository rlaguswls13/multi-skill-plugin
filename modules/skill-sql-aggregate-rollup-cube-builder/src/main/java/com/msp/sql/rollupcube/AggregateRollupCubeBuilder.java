package com.msp.sql.rollupcube;

import java.util.List;
import java.util.Objects;

/**
 * Builds ANSI SQL {@code GROUP BY ROLLUP}, {@code CUBE}, and {@code GROUPING SETS} clauses
 * with strict column identifier validation.
 */
public final class AggregateRollupCubeBuilder {

    private AggregateRollupCubeBuilder() {
    }

    public static String rollup(List<String> columns) {
        validateColumns(columns);
        return "GROUP BY ROLLUP (" + String.join(", ", columns) + ")";
    }

    public static String cube(List<String> columns) {
        validateColumns(columns);
        return "GROUP BY CUBE (" + String.join(", ", columns) + ")";
    }

    public static String groupingSets(List<List<String>> sets) {
        Objects.requireNonNull(sets, "sets must not be null");
        if (sets.isEmpty()) {
            throw new IllegalArgumentException("groupingSets must not be empty");
        }
        List<String> rendered = sets.stream().map(set -> {
            for (String col : set) {
                validateIdent(col);
            }
            return "(" + String.join(", ", set) + ")";
        }).toList();
        return "GROUP BY GROUPING SETS (" + String.join(", ", rendered) + ")";
    }

    private static void validateColumns(List<String> columns) {
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("columns must not be empty");
        }
        for (String col : columns) {
            validateIdent(col);
        }
    }

    private static void validateIdent(String col) {
        if (col == null || !col.matches("[A-Za-z_][A-Za-z0-9_.]*")) {
            throw new IllegalArgumentException("Invalid SQL column: " + col);
        }
    }
}
