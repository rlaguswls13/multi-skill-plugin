package com.msp.cloud.configschema;

import java.util.Objects;

/**
 * Single configuration schema violation captured during validation.
 *
 * @param key         offending configuration key
 * @param code        machine-readable violation code
 * @param message     human-readable explanation
 * @param actualValue raw value observed in config (may be {@code null} when missing)
 */
public record ValidationViolation(String key, String code, String message, String actualValue) {

    public static final String CODE_MISSING_REQUIRED = "MISSING_REQUIRED";
    public static final String CODE_INVALID_TYPE = "INVALID_TYPE";
    public static final String CODE_OUT_OF_RANGE = "OUT_OF_RANGE";
    public static final String CODE_INVALID_ENUM_VALUE = "INVALID_ENUM_VALUE";
    public static final String CODE_UNKNOWN_KEY = "UNKNOWN_KEY";

    public ValidationViolation {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        Objects.requireNonNull(code, "code must not be null");
        Objects.requireNonNull(message, "message must not be null");
    }
}
