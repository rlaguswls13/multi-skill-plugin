package com.msp.test.jsonsnapshot;

import java.util.List;

/**
 * Result of comparing actual JSON against an expected JSON string or golden snapshot file.
 */
public record SnapshotVerificationResult(
        boolean matched,
        boolean updated,
        List<SnapshotDiff> diffs
) {

    public SnapshotVerificationResult {
        diffs = diffs == null ? List.of() : List.copyOf(diffs);
    }

    /**
     * Produces a human-readable structured verification report.
     */
    public String report() {
        if (updated) {
            return "Snapshot UPDATED with actual JSON.";
        }
        if (matched) {
            return "Snapshot MATCHED (0 differences).";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Snapshot MISMATCH (").append(diffs.size()).append(" difference");
        if (diffs.size() != 1) {
            sb.append('s');
        }
        sb.append("):");
        for (int i = 0; i < diffs.size(); i++) {
            sb.append("\n  ").append(i + 1).append(") ").append(diffs.get(i));
        }
        return sb.toString();
    }
}
