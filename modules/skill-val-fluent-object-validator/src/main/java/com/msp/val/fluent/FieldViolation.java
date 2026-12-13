package com.msp.val.fluent;

import java.util.Objects;

/**
 * Immutable record representing a single field-level validation violation.
 */
public record FieldViolation(
        String fieldPath,
        String errorCode,
        String message,
        Object rejectedValue) {

    public FieldViolation {
        Objects.requireNonNull(fieldPath, "fieldPath must not be null");
        Objects.requireNonNull(errorCode, "errorCode must not be null");
        Objects.requireNonNull(message, "message must not be null");
    }

    public FieldViolation withPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return this;
        }
        String combined = fieldPath.isEmpty() ? prefix : prefix + "." + fieldPath;
        return new FieldViolation(combined, errorCode, message, rejectedValue);
    }
}
