package com.msp.cloud.releasegate;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 automated Go/No-Go release readiness checklist auditor.
 */
public final class ReleaseChecklistAuditor {

    public record CheckItem(String name, boolean required, boolean passed, String detail) {
        public CheckItem {
            Objects.requireNonNull(name, "name must not be null");
            detail = detail == null ? "" : detail;
        }
    }

    public record AuditReport(boolean goForRelease, List<String> blockingFailures, List<String> warnings) {
        public AuditReport {
            blockingFailures = List.copyOf(blockingFailures);
            warnings = List.copyOf(warnings);
        }
    }

    private ReleaseChecklistAuditor() {
    }

    public static AuditReport evaluate(List<CheckItem> items) {
        Objects.requireNonNull(items, "items must not be null");
        List<String> blockers = new java.util.ArrayList<>();
        List<String> warnings = new java.util.ArrayList<>();
        for (CheckItem item : items) {
            if (!item.passed()) {
                String msg = item.detail().isEmpty() ? item.name() : item.name() + ": " + item.detail();
                if (item.required()) {
                    blockers.add(msg);
                } else {
                    warnings.add(msg);
                }
            }
        }
        return new AuditReport(blockers.isEmpty(), blockers, warnings);
    }
}
