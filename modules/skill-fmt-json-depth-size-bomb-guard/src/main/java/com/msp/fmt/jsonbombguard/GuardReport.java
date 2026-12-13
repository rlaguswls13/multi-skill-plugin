package com.msp.fmt.jsonbombguard;

import java.util.List;

/**
 * Structured inspection report produced by {@link JsonBombGuard}.
 */
public record GuardReport(
        boolean safe,
        long inputBytes,
        int maxObservedDepth,
        int totalKeys,
        int maxObservedStringLength,
        int maxObservedArrayLength,
        List<GuardViolation> violations
) {
    public GuardReport {
        violations = List.copyOf(violations);
    }
}
