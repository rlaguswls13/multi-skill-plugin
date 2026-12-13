package com.msp.sql.explain;

/**
 * Normalized operator node extracted from a PostgreSQL or MySQL EXPLAIN plan.
 */
public record PlanNode(
        String operation,
        String relation,
        Double startupCost,
        Double totalCost,
        Long estimatedRows,
        Long actualRows,
        String accessType,
        String extra
) {
    public PlanNode {
        operation = operation == null ? "" : operation.trim();
        relation = relation == null ? "" : relation.trim();
        accessType = accessType == null ? "" : accessType.trim();
        extra = extra == null ? "" : extra.trim();
    }
}
