package com.msp.sql.ddldiff;

import java.util.List;
import java.util.Objects;

/**
 * Immutable table constraint specification.
 */
public record ConstraintSpec(
        String name,
        ConstraintType type,
        List<String> columns,
        String referenceTable,
        List<String> referenceColumns,
        String checkExpression
) {
    public ConstraintSpec {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Constraint name must not be blank");
        }
        Objects.requireNonNull(type, "Constraint type must not be null");
        name = name.trim();
        columns = columns == null ? List.of() : List.copyOf(columns);
        referenceColumns = referenceColumns == null ? List.of() : List.copyOf(referenceColumns);
        if (referenceTable != null) {
            referenceTable = referenceTable.trim();
        }
        if (checkExpression != null) {
            checkExpression = checkExpression.trim();
        }
        if (type == ConstraintType.CHECK) {
            if (checkExpression == null || checkExpression.isBlank()) {
                throw new IllegalArgumentException("CHECK constraint requires checkExpression: " + name);
            }
        } else {
            if (columns.isEmpty()) {
                throw new IllegalArgumentException(type + " constraint requires at least one column: " + name);
            }
            if (type == ConstraintType.FOREIGN_KEY) {
                if (referenceTable == null || referenceTable.isBlank() || referenceColumns.isEmpty()) {
                    throw new IllegalArgumentException(
                            "FOREIGN_KEY constraint requires referenceTable and referenceColumns: " + name);
                }
            }
        }
    }

    public static ConstraintSpec primaryKey(String name, List<String> columns) {
        return new ConstraintSpec(name, ConstraintType.PRIMARY_KEY, columns, null, List.of(), null);
    }

    public static ConstraintSpec unique(String name, List<String> columns) {
        return new ConstraintSpec(name, ConstraintType.UNIQUE, columns, null, List.of(), null);
    }

    public static ConstraintSpec foreignKey(
            String name,
            List<String> columns,
            String referenceTable,
            List<String> referenceColumns
    ) {
        return new ConstraintSpec(name, ConstraintType.FOREIGN_KEY, columns, referenceTable, referenceColumns, null);
    }

    public static ConstraintSpec check(String name, String checkExpression) {
        return new ConstraintSpec(name, ConstraintType.CHECK, List.of(), null, List.of(), checkExpression);
    }
}
