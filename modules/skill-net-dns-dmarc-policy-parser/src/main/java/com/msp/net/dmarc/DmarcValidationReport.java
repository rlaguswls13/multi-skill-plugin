package com.msp.net.dmarc;

import java.util.List;
import java.util.Objects;

/**
 * Validation report for a parsed DMARC TXT record.
 */
public record DmarcValidationReport(
        boolean valid,
        List<String> errors,
        List<String> warnings
) {
    public DmarcValidationReport {
        Objects.requireNonNull(errors, "errors must not be null");
        Objects.requireNonNull(warnings, "warnings must not be null");
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }
}
