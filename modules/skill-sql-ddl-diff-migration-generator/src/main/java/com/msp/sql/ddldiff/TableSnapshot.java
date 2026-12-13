package com.msp.sql.ddldiff;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable snapshot of a single relational table's columns, constraints, and indexes.
 */
public final class TableSnapshot {

    private final String tableName;
    private final List<ColumnSpec> columns;
    private final List<ConstraintSpec> constraints;
    private final List<IndexSpec> indexes;

    public TableSnapshot(
            String tableName,
            List<ColumnSpec> columns,
            List<ConstraintSpec> constraints,
            List<IndexSpec> indexes
    ) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName must not be blank");
        }
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("Table must have at least one column: " + tableName);
        }
        this.tableName = tableName.trim();
        this.columns = List.copyOf(columns);
        this.constraints = constraints == null ? List.of() : List.copyOf(constraints);
        this.indexes = indexes == null ? List.of() : List.copyOf(indexes);
    }

    public static Builder builder(String tableName) {
        return new Builder(tableName);
    }

    public String tableName() {
        return tableName;
    }

    public List<ColumnSpec> columns() {
        return columns;
    }

    public List<ConstraintSpec> constraints() {
        return constraints;
    }

    public List<IndexSpec> indexes() {
        return indexes;
    }

    public Map<String, ColumnSpec> columnMap() {
        Map<String, ColumnSpec> map = new LinkedHashMap<>();
        for (ColumnSpec col : columns) {
            map.put(col.name(), col);
        }
        return map;
    }

    public Map<String, ConstraintSpec> constraintMap() {
        Map<String, ConstraintSpec> map = new LinkedHashMap<>();
        for (ConstraintSpec c : constraints) {
            map.put(c.name(), c);
        }
        return map;
    }

    public Map<String, IndexSpec> indexMap() {
        Map<String, IndexSpec> map = new LinkedHashMap<>();
        for (IndexSpec idx : indexes) {
            map.put(idx.name(), idx);
        }
        return map;
    }

    public static final class Builder {
        private final String tableName;
        private final List<ColumnSpec> columns = new ArrayList<>();
        private final List<ConstraintSpec> constraints = new ArrayList<>();
        private final List<IndexSpec> indexes = new ArrayList<>();

        private Builder(String tableName) {
            if (tableName == null || tableName.isBlank()) {
                throw new IllegalArgumentException("tableName must not be blank");
            }
            this.tableName = tableName.trim();
        }

        public Builder column(ColumnSpec column) {
            this.columns.add(Objects.requireNonNull(column, "column must not be null"));
            return this;
        }

        public Builder constraint(ConstraintSpec constraint) {
            this.constraints.add(Objects.requireNonNull(constraint, "constraint must not be null"));
            return this;
        }

        public Builder index(IndexSpec index) {
            this.indexes.add(Objects.requireNonNull(index, "index must not be null"));
            return this;
        }

        public TableSnapshot build() {
            return new TableSnapshot(tableName, columns, constraints, indexes);
        }
    }
}
