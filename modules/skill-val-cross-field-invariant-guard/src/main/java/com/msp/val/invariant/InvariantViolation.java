package com.msp.val.invariant;

import java.util.List;
import java.util.Objects;

/**
 * Immutable violation emitted when a cross-field invariant rule fails.
 */
public record InvariantViolation(
        String ruleName,
        List<String> fields,
        String errorCode,
        String message) {

    public InvariantViolation {
        Objects.requireNonNull(ruleName, "ruleName must not be null");
        Objects.requireNonNull(fields, "fields must not be null");
        Objects.requireNonNull(errorCode, "errorCode must not be null");
        Objects.requireNonNull(message, "message must not be null");
        fields = List.copyOf(fields);
    }
}
