package com.msp.val.fluent;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Immutable result of running a {@link FluentValidator} against a target object.
 */
public record ValidationResult(List<FieldViolation> violations) {

    public ValidationResult {
        Objects.requireNonNull(violations, "violations must not be null");
        violations = List.copyOf(violations);
    }

    public static ValidationResult valid() {
        return new ValidationResult(List.of());
    }

    public boolean isValid() {
        return violations.isEmpty();
    }

    public boolean hasErrors() {
        return !violations.isEmpty();
    }

    public int errorCount() {
        return violations.size();
    }

    public List<FieldViolation> violationsForField(String fieldPath) {
        Objects.requireNonNull(fieldPath, "fieldPath must not be null");
        return violations.stream()
                .filter(v -> v.fieldPath().equals(fieldPath))
                .toList();
    }

    public List<String> errorCodes() {
        return violations.stream()
                .map(FieldViolation::errorCode)
                .toList();
    }

    public void throwIfInvalid() {
        if (hasErrors()) {
            throw new DomainValidationException(this);
        }
    }

    public String formatSummary() {
        if (isValid()) {
            return "VALID";
        }
        return violations.stream()
                .map(v -> v.fieldPath() + " [" + v.errorCode() + "]: " + v.message())
                .collect(Collectors.joining("; "));
    }
}
