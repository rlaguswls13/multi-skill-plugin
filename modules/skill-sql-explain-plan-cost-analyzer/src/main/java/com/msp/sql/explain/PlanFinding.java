package com.msp.sql.explain;

import java.util.Objects;

/**
 * Single bottleneck finding detected in an EXPLAIN plan along with an actionable tip.
 */
public record PlanFinding(
        Severity severity,
        FindingCode code,
        String target,
        String message,
        String optimizationTip
) {
    public PlanFinding {
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(code, "code must not be null");
        target = target == null ? "" : target.trim();
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
        if (optimizationTip == null || optimizationTip.isBlank()) {
            throw new IllegalArgumentException("optimizationTip must not be blank");
        }
    }
}
