package com.msp.sql.erd;

import java.util.Objects;

/**
 * Foreign-key relationship between two tables in an {@link ErdSchema}.
 */
public record ErdRelationship(
        String fromTable,
        String toTable,
        Cardinality cardinality,
        String label
) {
    public ErdRelationship {
        if (fromTable == null || fromTable.isBlank()) {
            throw new IllegalArgumentException("fromTable must not be blank");
        }
        if (toTable == null || toTable.isBlank()) {
            throw new IllegalArgumentException("toTable must not be blank");
        }
        Objects.requireNonNull(cardinality, "cardinality must not be null");
        fromTable = fromTable.trim();
        toTable = toTable.trim();
        label = (label == null || label.isBlank()) ? "references" : label.trim();
    }
}
