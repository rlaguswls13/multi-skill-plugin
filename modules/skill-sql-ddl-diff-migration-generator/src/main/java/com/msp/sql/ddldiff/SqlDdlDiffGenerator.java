package com.msp.sql.ddldiff;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Pure Java 21 comparator for two table or schema snapshots that generates
 * deterministic PostgreSQL or MySQL DDL migration statements.
 */
public final class SqlDdlDiffGenerator {

    private SqlDdlDiffGenerator() {
    }

    /**
     * Computes DDL changes needed to evolve {@code before} into {@code after}.
     */
    public static MigrationPlan diffTable(TableSnapshot before, TableSnapshot after, DdlDialect dialect) {
        Objects.requireNonNull(before, "before must not be null");
        Objects.requireNonNull(after, "after must not be null");
        Objects.requireNonNull(dialect, "dialect must not be null");
        if (!before.tableName().equals(after.tableName())) {
            throw new IllegalArgumentException(
                    "Table names must match for diffTable: " + before.tableName() + " vs " + after.tableName());
        }

        List<DdlChange> changes = new ArrayList<>();
        diffTableInto(before, after, dialect, changes);
        return new MigrationPlan(dialect, changes);
    }

    /**
     * Computes DDL changes needed to evolve an entire {@link SchemaSnapshot} into another.
     */
    public static MigrationPlan diffSchema(SchemaSnapshot before, SchemaSnapshot after, DdlDialect dialect) {
        Objects.requireNonNull(before, "before must not be null");
        Objects.requireNonNull(after, "after must not be null");
        Objects.requireNonNull(dialect, "dialect must not be null");

        Map<String, TableSnapshot> beforeTables = before.tableMap();
        Map<String, TableSnapshot> afterTables = after.tableMap();
        List<DdlChange> changes = new ArrayList<>();

        // 1. New tables
        for (TableSnapshot afterTable : after.tables()) {
            if (!beforeTables.containsKey(afterTable.tableName())) {
                changes.add(new DdlChange(
                        ChangeType.CREATE_TABLE,
                        afterTable.tableName(),
                        afterTable.tableName(),
                        buildCreateTable(afterTable, dialect)
                ));
                for (IndexSpec idx : afterTable.indexes()) {
                    changes.add(new DdlChange(
                            ChangeType.CREATE_INDEX,
                            afterTable.tableName(),
                            idx.name(),
                            buildCreateIndex(afterTable.tableName(), idx, dialect)
                    ));
                }
            }
        }

        // 2. Modified tables
        for (TableSnapshot afterTable : after.tables()) {
            TableSnapshot beforeTable = beforeTables.get(afterTable.tableName());
            if (beforeTable != null) {
                diffTableInto(beforeTable, afterTable, dialect, changes);
            }
        }

        // 3. Dropped tables
        for (TableSnapshot beforeTable : before.tables()) {
            if (!afterTables.containsKey(beforeTable.tableName())) {
                changes.add(new DdlChange(
                        ChangeType.DROP_TABLE,
                        beforeTable.tableName(),
                        beforeTable.tableName(),
                        "DROP TABLE " + dialect.quoteIdentifier(beforeTable.tableName()) + ";"
                ));
            }
        }

        return new MigrationPlan(dialect, changes);
    }

    private static void diffTableInto(
            TableSnapshot before,
            TableSnapshot after,
            DdlDialect dialect,
            List<DdlChange> changes
    ) {
        String table = after.tableName();
        String qTable = dialect.quoteIdentifier(table);

        Map<String, ColumnSpec> beforeCols = before.columnMap();
        Map<String, ColumnSpec> afterCols = after.columnMap();
        Map<String, ConstraintSpec> beforeConstraints = before.constraintMap();
        Map<String, ConstraintSpec> afterConstraints = after.constraintMap();
        Map<String, IndexSpec> beforeIndexes = before.indexMap();
        Map<String, IndexSpec> afterIndexes = after.indexMap();

        // Drop removed or changed constraints first (so columns can be altered/dropped safely)
        for (ConstraintSpec oldC : before.constraints()) {
            ConstraintSpec newC = afterConstraints.get(oldC.name());
            if (newC == null || !oldC.equals(newC)) {
                changes.add(new DdlChange(
                        ChangeType.DROP_CONSTRAINT,
                        table,
                        oldC.name(),
                        buildDropConstraint(qTable, oldC, dialect)
                ));
            }
        }

        // Drop removed or changed indexes
        for (IndexSpec oldIdx : before.indexes()) {
            IndexSpec newIdx = afterIndexes.get(oldIdx.name());
            if (newIdx == null || !oldIdx.equals(newIdx)) {
                changes.add(new DdlChange(
                        ChangeType.DROP_INDEX,
                        table,
                        oldIdx.name(),
                        buildDropIndex(qTable, oldIdx, dialect)
                ));
            }
        }

        // Added & modified columns
        for (ColumnSpec newCol : after.columns()) {
            ColumnSpec oldCol = beforeCols.get(newCol.name());
            if (oldCol == null) {
                changes.add(new DdlChange(
                        ChangeType.ADD_COLUMN,
                        table,
                        newCol.name(),
                        "ALTER TABLE " + qTable + " ADD COLUMN " + buildColumnDefinition(newCol, dialect) + ";"
                ));
            } else {
                diffColumn(table, qTable, oldCol, newCol, dialect, changes);
            }
        }

        // Dropped columns
        for (ColumnSpec oldCol : before.columns()) {
            if (!afterCols.containsKey(oldCol.name())) {
                changes.add(new DdlChange(
                        ChangeType.DROP_COLUMN,
                        table,
                        oldCol.name(),
                        "ALTER TABLE " + qTable + " DROP COLUMN " + dialect.quoteIdentifier(oldCol.name()) + ";"
                ));
            }
        }

        // Added or recreated constraints
        for (ConstraintSpec newC : after.constraints()) {
            ConstraintSpec oldC = beforeConstraints.get(newC.name());
            if (oldC == null || !oldC.equals(newC)) {
                changes.add(new DdlChange(
                        ChangeType.ADD_CONSTRAINT,
                        table,
                        newC.name(),
                        "ALTER TABLE " + qTable + " ADD " + buildConstraintDefinition(newC, dialect) + ";"
                ));
            }
        }

        // Added or recreated indexes
        for (IndexSpec newIdx : after.indexes()) {
            IndexSpec oldIdx = beforeIndexes.get(newIdx.name());
            if (oldIdx == null || !oldIdx.equals(newIdx)) {
                changes.add(new DdlChange(
                        ChangeType.CREATE_INDEX,
                        table,
                        newIdx.name(),
                        buildCreateIndex(table, newIdx, dialect)
                ));
            }
        }
    }

    private static void diffColumn(
            String table,
            String qTable,
            ColumnSpec oldCol,
            ColumnSpec newCol,
            DdlDialect dialect,
            List<DdlChange> changes
    ) {
        boolean typeChanged = !oldCol.sameTypeAs(newCol);
        boolean nullChanged = oldCol.nullable() != newCol.nullable();
        boolean defaultChanged = !oldCol.sameDefaultAs(newCol);

        if (!typeChanged && !nullChanged && !defaultChanged) {
            return;
        }

        if (dialect == DdlDialect.MYSQL) {
            changes.add(new DdlChange(
                    ChangeType.MODIFY_COLUMN,
                    table,
                    newCol.name(),
                    "ALTER TABLE " + qTable + " MODIFY COLUMN " + buildColumnDefinition(newCol, dialect) + ";"
            ));
            return;
        }

        // PostgreSQL emits granular ALTER COLUMN statements
        String qCol = dialect.quoteIdentifier(newCol.name());
        if (typeChanged) {
            changes.add(new DdlChange(
                    ChangeType.ALTER_COLUMN_TYPE,
                    table,
                    newCol.name(),
                    "ALTER TABLE " + qTable + " ALTER COLUMN " + qCol + " TYPE " + newCol.dataType() + ";"
            ));
        }
        if (nullChanged) {
            String nullAction = newCol.nullable() ? "DROP NOT NULL" : "SET NOT NULL";
            changes.add(new DdlChange(
                    ChangeType.ALTER_COLUMN_NULLABILITY,
                    table,
                    newCol.name(),
                    "ALTER TABLE " + qTable + " ALTER COLUMN " + qCol + " " + nullAction + ";"
            ));
        }
        if (defaultChanged) {
            String defaultAction = newCol.defaultValue() == null
                    ? "DROP DEFAULT"
                    : "SET DEFAULT " + newCol.defaultValue();
            changes.add(new DdlChange(
                    ChangeType.ALTER_COLUMN_DEFAULT,
                    table,
                    newCol.name(),
                    "ALTER TABLE " + qTable + " ALTER COLUMN " + qCol + " " + defaultAction + ";"
            ));
        }
    }

    private static String buildCreateTable(TableSnapshot table, DdlDialect dialect) {
        List<String> elements = new ArrayList<>();
        List<String> pkCols = new ArrayList<>();
        for (ColumnSpec col : table.columns()) {
            elements.add(buildColumnDefinition(col, dialect));
            if (col.primaryKey()) {
                pkCols.add(dialect.quoteIdentifier(col.name()));
            }
        }
        boolean hasExplicitPkConstraint = table.constraints().stream()
                .anyMatch(c -> c.type() == ConstraintType.PRIMARY_KEY);
        if (!pkCols.isEmpty() && !hasExplicitPkConstraint) {
            elements.add("PRIMARY KEY (" + String.join(", ", pkCols) + ")");
        }
        for (ConstraintSpec constraint : table.constraints()) {
            elements.add(buildConstraintDefinition(constraint, dialect));
        }
        return "CREATE TABLE " + dialect.quoteIdentifier(table.tableName())
                + " (" + String.join(", ", elements) + ");";
    }

    private static String buildColumnDefinition(ColumnSpec col, DdlDialect dialect) {
        StringBuilder sb = new StringBuilder();
        sb.append(dialect.quoteIdentifier(col.name())).append(' ').append(col.dataType());
        if (!col.nullable()) {
            sb.append(" NOT NULL");
        } else if (dialect == DdlDialect.MYSQL) {
            sb.append(" NULL");
        }
        if (col.defaultValue() != null) {
            sb.append(" DEFAULT ").append(col.defaultValue());
        }
        return sb.toString();
    }

    private static String buildConstraintDefinition(ConstraintSpec c, DdlDialect dialect) {
        String qName = dialect.quoteIdentifier(c.name());
        return switch (c.type()) {
            case PRIMARY_KEY -> "CONSTRAINT " + qName + " PRIMARY KEY (" + joinCols(c.columns(), dialect) + ")";
            case UNIQUE -> "CONSTRAINT " + qName + " UNIQUE (" + joinCols(c.columns(), dialect) + ")";
            case FOREIGN_KEY -> "CONSTRAINT " + qName + " FOREIGN KEY (" + joinCols(c.columns(), dialect) + ")"
                    + " REFERENCES " + dialect.quoteIdentifier(c.referenceTable())
                    + " (" + joinCols(c.referenceColumns(), dialect) + ")";
            case CHECK -> "CONSTRAINT " + qName + " CHECK (" + c.checkExpression() + ")";
        };
    }

    private static String buildDropConstraint(String qTable, ConstraintSpec c, DdlDialect dialect) {
        String qName = dialect.quoteIdentifier(c.name());
        if (dialect == DdlDialect.POSTGRES) {
            return "ALTER TABLE " + qTable + " DROP CONSTRAINT " + qName + ";";
        }
        return switch (c.type()) {
            case FOREIGN_KEY -> "ALTER TABLE " + qTable + " DROP FOREIGN KEY " + qName + ";";
            case UNIQUE -> "ALTER TABLE " + qTable + " DROP INDEX " + qName + ";";
            case CHECK -> "ALTER TABLE " + qTable + " DROP CHECK " + qName + ";";
            case PRIMARY_KEY -> "ALTER TABLE " + qTable + " DROP PRIMARY KEY;";
        };
    }

    private static String buildCreateIndex(String tableName, IndexSpec idx, DdlDialect dialect) {
        String unique = idx.unique() ? "UNIQUE " : "";
        return "CREATE " + unique + "INDEX " + dialect.quoteIdentifier(idx.name())
                + " ON " + dialect.quoteIdentifier(tableName)
                + " (" + joinCols(idx.columns(), dialect) + ");";
    }

    private static String buildDropIndex(String qTable, IndexSpec idx, DdlDialect dialect) {
        if (dialect == DdlDialect.MYSQL) {
            return "DROP INDEX " + dialect.quoteIdentifier(idx.name()) + " ON " + qTable + ";";
        }
        return "DROP INDEX " + dialect.quoteIdentifier(idx.name()) + ";";
    }

    private static String joinCols(List<String> columns, DdlDialect dialect) {
        return columns.stream()
                .map(dialect::quoteIdentifier)
                .collect(Collectors.joining(", "));
    }
}
