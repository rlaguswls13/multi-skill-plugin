package com.msp.cloud.configschema;

import java.util.List;
import java.util.Objects;

/**
 * Aggregated result of validating a configuration map against a {@link ConfigSchemaValidator}.
 */
public record ValidationReport(List<ValidationViolation> violations) {

    public ValidationReport {
        Objects.requireNonNull(violations, "violations must not be null");
        violations = List.copyOf(violations);
    }

    public boolean isValid() {
        return violations.isEmpty();
    }

    /**
     * Throws {@link ConfigSchemaValidationException} if at least one violation was recorded.
     */
    public void throwIfInvalid() {
        if (!isValid()) {
            throw new ConfigSchemaValidationException(this);
        }
    }

    /**
     * Formats all violations as a multi-line startup diagnostic summary.
     */
    public String formatReport() {
        if (isValid()) {
            return "Configuration schema validation passed (0 violations).";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Configuration schema validation failed with ")
                .append(violations.size())
                .append(violations.size() == 1 ? " violation:" : " violations:");
        for (ValidationViolation v : violations) {
            sb.append("\n - [").append(v.code()).append("] ")
                    .append(v.key()).append(": ").append(v.message());
        }
        return sb.toString();
    }
}
