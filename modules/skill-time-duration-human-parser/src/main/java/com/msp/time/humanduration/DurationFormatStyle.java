package com.msp.time.humanduration;

/**
 * Formatting style for converting {@link java.time.Duration} to human-readable strings.
 */
public enum DurationFormatStyle {
    /** Compact without spaces, e.g. {@code 1d4h15s} or {@code 2h30m}. */
    COMPACT,
    /** Compact with spaces between units, e.g. {@code 1d 4h 15s}. */
    SPACED_COMPACT,
    /** Verbose English unit names with singular/plural grammar, e.g. {@code 1 day 4 hours 15 seconds}. */
    VERBOSE,
    /** Standard ISO-8601 duration string, e.g. {@code PT28H15S}. */
    ISO_8601
}
