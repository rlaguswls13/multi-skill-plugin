package com.msp.val.invariant;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Immutable evaluation result of {@link CrossFieldInvariantGuard}.
 */
public record InvariantResult(List<InvariantViolation> violations) {

    public InvariantResult {
        Objects.requireNonNull(violations, "violations must not be null");
        violations = List.copyOf(violations);
    }

    public boolean isValid() {
        return violations.isEmpty();
    }

    public boolean hasViolations() {
        return !violations.isEmpty();
    }

    public int violationCount() {
        return violations.size();
    }

    public List<String> violatedRuleNames() {
        return violations.stream().map(InvariantViolation::ruleName).toList();
    }

    public void throwIfViolated() {
        if (hasViolations()) {
            throw new InvariantViolationException(this);
        }
    }

    public String formatSummary() {
        if (isValid()) {
            return "VALID";
        }
        return violations.stream()
                .map(v -> v.ruleName() + " (" + String.join(",", v.fields()) + ") [" + v.errorCode() + "]: " + v.message())
                .collect(Collectors.joining("; "));
    }
}
