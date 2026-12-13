package com.msp.sql.explain;

/**
 * Execution plan output dialect for {@link SqlExplainPlanAnalyzer}.
 */
public enum PlanDialect {
    AUTO,
    POSTGRES,
    MYSQL
}
