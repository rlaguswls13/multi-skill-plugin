package com.msp.val.fluent;

import java.util.Objects;

/**
 * Unchecked exception thrown when {@link ValidationResult#throwIfInvalid()} or
 * {@link FluentValidator#validateOrThrow(Object)} detects one or more violations.
 */
public final class DomainValidationException extends RuntimeException {

    private final ValidationResult result;

    public DomainValidationException(ValidationResult result) {
        super("Validation failed (" + Objects.requireNonNull(result, "result must not be null").errorCount()
                + " error(s)): " + result.formatSummary());
        this.result = result;
    }

    public ValidationResult result() {
        return result;
    }
}
