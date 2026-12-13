package com.msp.val.krid;

/**
 * Immutable validation result for a South Korean passport number.
 */
public record PassportValidationResult(
        boolean valid,
        String normalized,
        PassportType type,
        boolean nextGenFormat,
        String errorReason) {

    public static PassportValidationResult ok(String normalized, PassportType type, boolean nextGenFormat) {
        return new PassportValidationResult(true, normalized, type, nextGenFormat, null);
    }

    public static PassportValidationResult invalid(String normalized, String errorReason) {
        return new PassportValidationResult(false, normalized, PassportType.UNKNOWN, false, errorReason);
    }
}
