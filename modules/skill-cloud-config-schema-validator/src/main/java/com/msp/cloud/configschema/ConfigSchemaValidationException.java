package com.msp.cloud.configschema;

import java.util.Objects;

/**
 * Fail-fast exception thrown when startup configuration fails schema validation.
 */
public final class ConfigSchemaValidationException extends IllegalStateException {

    private final ValidationReport report;

    public ConfigSchemaValidationException(ValidationReport report) {
        super(Objects.requireNonNull(report, "report must not be null").formatReport());
        this.report = report;
    }

    public ValidationReport report() {
        return report;
    }
}
