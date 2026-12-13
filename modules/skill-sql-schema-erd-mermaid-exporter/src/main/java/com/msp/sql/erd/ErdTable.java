package com.msp.sql.erd;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable entity (table) metadata for Mermaid ERD export.
 */
public final class ErdTable {

    private final String name;
    private final List<ErdColumn> columns;

    public ErdTable(String name, List<ErdColumn> columns) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Table name must not be blank");
        }
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("Table must have at least one column: " + name);
        }
        this.name = name.trim();
        this.columns = List.copyOf(columns);
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    public String name() {
        return name;
    }

    public List<ErdColumn> columns() {
        return columns;
    }

    public static final class Builder {
        private final String name;
        private final List<ErdColumn> columns = new ArrayList<>();

        private Builder(String name) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Table name must not be blank");
            }
            this.name = name.trim();
        }

        public Builder column(ErdColumn column) {
            this.columns.add(Objects.requireNonNull(column, "column must not be null"));
            return this;
        }

        public ErdTable build() {
            return new ErdTable(name, columns);
        }
    }
}
