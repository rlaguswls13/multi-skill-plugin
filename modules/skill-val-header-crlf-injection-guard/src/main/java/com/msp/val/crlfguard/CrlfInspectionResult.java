package com.msp.val.crlfguard;

import java.util.List;

/**
 * Result of inspecting an HTTP header name or value for CRLF / response-splitting sequences.
 */
public record CrlfInspectionResult(
        boolean safe,
        List<CrlfFinding> findings,
        String reason
) {
    public CrlfInspectionResult {
        findings = findings == null ? List.of() : List.copyOf(findings);
    }

    public static CrlfInspectionResult ok() {
        return new CrlfInspectionResult(true, List.of(), "No CRLF or line separator sequences detected");
    }

    public static CrlfInspectionResult unsafe(List<CrlfFinding> findings) {
        return new CrlfInspectionResult(
                false,
                findings,
                "Detected " + findings.size() + " CRLF/line-splitting sequence(s)");
    }
}
