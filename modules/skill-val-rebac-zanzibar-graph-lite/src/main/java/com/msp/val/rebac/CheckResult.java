package com.msp.val.rebac;

import java.util.List;

/**
 * Result of a Zanzibar ReBAC permission check including resolution trace and cycle detection flag.
 */
public record CheckResult(
        boolean allowed,
        List<String> resolutionPath,
        boolean cycleDetected
) {
    public CheckResult {
        resolutionPath = resolutionPath == null ? List.of() : List.copyOf(resolutionPath);
    }
}
