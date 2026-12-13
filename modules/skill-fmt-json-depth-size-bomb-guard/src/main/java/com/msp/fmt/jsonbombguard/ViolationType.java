package com.msp.fmt.jsonbombguard;

/**
 * Type of structural or size limit violation detected by {@link JsonBombGuard}.
 */
public enum ViolationType {
    MAX_INPUT_BYTES_EXCEEDED,
    MAX_DEPTH_EXCEEDED,
    MAX_TOTAL_KEYS_EXCEEDED,
    MAX_STRING_LENGTH_EXCEEDED,
    MAX_ARRAY_LENGTH_EXCEEDED,
    MALFORMED_JSON
}
