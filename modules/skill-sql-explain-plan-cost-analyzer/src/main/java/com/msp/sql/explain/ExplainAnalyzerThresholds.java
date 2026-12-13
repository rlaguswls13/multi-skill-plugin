package com.msp.sql.explain;

/**
 * Configurable thresholds for flagging costly execution plan operators.
 */
public record ExplainAnalyzerThresholds(
        double highCostThreshold,
        long highRowsThreshold,
        double rowDriftRatioThreshold
) {
    public ExplainAnalyzerThresholds {
        if (highCostThreshold <= 0.0 || Double.isNaN(highCostThreshold)) {
            throw new IllegalArgumentException("highCostThreshold must be > 0");
        }
        if (highRowsThreshold <= 0L) {
            throw new IllegalArgumentException("highRowsThreshold must be > 0");
        }
        if (rowDriftRatioThreshold <= 1.0 || Double.isNaN(rowDriftRatioThreshold)) {
            throw new IllegalArgumentException("rowDriftRatioThreshold must be > 1.0");
        }
    }

    public static ExplainAnalyzerThresholds defaults() {
        return new ExplainAnalyzerThresholds(1_000.0, 10_000L, 10.0);
    }
}
