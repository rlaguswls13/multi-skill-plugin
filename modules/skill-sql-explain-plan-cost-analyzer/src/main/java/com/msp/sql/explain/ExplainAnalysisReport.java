package com.msp.sql.explain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Full diagnostic report produced by {@link SqlExplainPlanAnalyzer}.
 */
public record ExplainAnalysisReport(
        PlanDialect detectedDialect,
        List<PlanNode> nodes,
        List<PlanFinding> findings,
        double maxCost,
        long maxEstimatedRows
) {
    public ExplainAnalysisReport {
        Objects.requireNonNull(detectedDialect, "detectedDialect must not be null");
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        findings = findings == null ? List.of() : List.copyOf(findings);
    }

    public boolean hasCriticalFindings() {
        return findings.stream().anyMatch(f -> f.severity() == Severity.CRITICAL);
    }

    public boolean isHealthy() {
        return findings.stream().noneMatch(f -> f.severity() == Severity.CRITICAL || f.severity() == Severity.WARNING);
    }

    public List<PlanFinding> findingsBySeverity(Severity severity) {
        Objects.requireNonNull(severity, "severity must not be null");
        return findings.stream().filter(f -> f.severity() == severity).toList();
    }

    public boolean hasFinding(FindingCode code) {
        Objects.requireNonNull(code, "code must not be null");
        return findings.stream().anyMatch(f -> f.code() == code);
    }

    public String summary() {
        long critical = findings.stream().filter(f -> f.severity() == Severity.CRITICAL).count();
        long warning = findings.stream().filter(f -> f.severity() == Severity.WARNING).count();
        return String.format(
                Locale.ROOT,
                "dialect=%s, nodes=%d, maxCost=%.2f, maxRows=%d, critical=%d, warning=%d",
                detectedDialect, nodes.size(), maxCost, maxEstimatedRows, critical, warning
        );
    }
}
