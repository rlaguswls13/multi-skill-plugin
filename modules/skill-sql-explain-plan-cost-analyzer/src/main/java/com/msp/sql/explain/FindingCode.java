package com.msp.sql.explain;

/**
 * Standardized diagnostic codes emitted by {@link SqlExplainPlanAnalyzer}.
 */
public enum FindingCode {
    FULL_TABLE_SCAN,
    FULL_INDEX_SCAN,
    FILESORT,
    TEMPORARY_TABLE,
    HIGH_COST,
    HIGH_ROWS_SCANNED,
    ROW_ESTIMATE_DRIFT,
    EXTERNAL_SORT_SPILL,
    NO_INDEX_USED
}
