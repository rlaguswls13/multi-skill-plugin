package com.msp.test.softassert;

import java.util.Objects;

/**
 * Immutable record representing a single recorded soft assertion failure.
 *
 * @param index   1-based order in which the failure was recorded
 * @param label   assertion check type (e.g., {@code assertEquals}, {@code assertTrue})
 * @param message detailed diagnostic failure message
 * @param cause   optional underlying exception (may be {@code null})
 */
public record AssertionFailure(int index, String label, String message, Throwable cause) {

    public AssertionFailure {
        if (index < 1) {
            throw new IllegalArgumentException("index must be >= 1: " + index);
        }
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(message, "message must not be null");
    }

    public String formatted() {
        String base = "  " + index + ") [" + label + "] " + message;
        if (cause != null) {
            return base + " (caused by " + cause.getClass().getSimpleName() + ": " + cause.getMessage() + ")";
        }
        return base;
    }
}
