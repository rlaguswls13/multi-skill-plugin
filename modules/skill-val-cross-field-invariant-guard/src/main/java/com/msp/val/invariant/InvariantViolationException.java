package com.msp.val.invariant;

import java.util.Objects;

/**
 * Unchecked exception raised when a cross-field invariant check fails under {@link CrossFieldInvariantGuard#requireValid(Object)}.
 */
public final class InvariantViolationException extends RuntimeException {

    private final InvariantResult result;

    public InvariantViolationException(InvariantResult result) {
        super("Cross-field invariant violation (" + Objects.requireNonNull(result, "result must not be null").violationCount()
                + "): " + result.formatSummary());
        this.result = result;
    }

    public InvariantResult result() {
        return result;
    }
}
