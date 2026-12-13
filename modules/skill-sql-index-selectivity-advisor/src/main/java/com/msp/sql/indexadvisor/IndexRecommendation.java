package com.msp.sql.indexadvisor;

import java.util.List;

/**
 * Recommended composite B-Tree index with optional covering INCLUDE columns,
 * generated DDL, and human-readable rationale/warnings.
 */
public record IndexRecommendation(
        String tableName,
        String suggestedIndexName,
        List<String> keyColumns,
        List<String> includeColumns,
        String createIndexDdl,
        boolean covering,
        double estimatedSelectivity,
        List<String> rationale,
        List<String> warnings
) {
    public IndexRecommendation {
        keyColumns = keyColumns == null ? List.of() : List.copyOf(keyColumns);
        includeColumns = includeColumns == null ? List.of() : List.copyOf(includeColumns);
        rationale = rationale == null ? List.of() : List.copyOf(rationale);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public boolean hasRecommendation() {
        return !keyColumns.isEmpty();
    }
}
