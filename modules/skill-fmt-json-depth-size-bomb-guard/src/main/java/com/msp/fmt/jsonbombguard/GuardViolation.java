package com.msp.fmt.jsonbombguard;

/**
 * Details of a single guard violation encountered while inspecting or parsing JSON.
 */
public record GuardViolation(
        ViolationType type,
        String message,
        long observed,
        long limit,
        int line,
        int column
) {
}
