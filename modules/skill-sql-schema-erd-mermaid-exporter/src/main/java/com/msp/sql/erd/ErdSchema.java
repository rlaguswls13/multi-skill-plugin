package com.msp.sql.erd;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable relational ERD schema containing tables and relationships.
 */
public final class ErdSchema {

    private final List<ErdTable> tables;
    private final List<ErdRelationship> relationships;

    public ErdSchema(List<ErdTable> tables, List<ErdRelationship> relationships) {
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("ErdSchema must contain at least one table");
        }
        this.tables = List.copyOf(tables);
        this.relationships = relationships == null ? List.of() : List.copyOf(relationships);
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<ErdTable> tables() {
        return tables;
    }

    public List<ErdRelationship> relationships() {
        return relationships;
    }

    public static final class Builder {
        private final List<ErdTable> tables = new ArrayList<>();
        private final List<ErdRelationship> relationships = new ArrayList<>();

        private Builder() {
        }

        public Builder table(ErdTable table) {
            this.tables.add(Objects.requireNonNull(table, "table must not be null"));
            return this;
        }

        public Builder relationship(ErdRelationship relationship) {
            this.relationships.add(Objects.requireNonNull(relationship, "relationship must not be null"));
            return this;
        }

        public Builder relationship(String fromTable, String toTable, Cardinality cardinality, String label) {
            this.relationships.add(new ErdRelationship(fromTable, toTable, cardinality, label));
            return this;
        }

        public ErdSchema build() {
            return new ErdSchema(tables, relationships);
        }
    }
}
