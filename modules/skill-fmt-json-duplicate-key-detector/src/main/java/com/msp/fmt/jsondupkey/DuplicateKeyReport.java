package com.msp.fmt.jsondupkey;

import java.util.List;

/**
 * Result of scanning a JSON document for duplicate object keys.
 */
public record DuplicateKeyReport(
        List<DuplicateKeyFinding> findings,
        int totalObjectsScanned,
        int totalKeysScanned
) {
    public DuplicateKeyReport {
        findings = List.copyOf(findings);
    }

    public boolean hasDuplicates() {
        return !findings.isEmpty();
    }
}
