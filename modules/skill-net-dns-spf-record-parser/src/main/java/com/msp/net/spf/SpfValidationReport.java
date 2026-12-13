package com.msp.net.spf;

import java.util.List;
import java.util.Objects;

/**
 * Validation summary for an SPF record, including RFC 7208 10-DNS-lookup accounting.
 */
public record SpfValidationReport(
        boolean valid,
        int dnsLookupCount,
        int maxDnsLookups,
        List<String> errors,
        List<String> warnings
) {
    public SpfValidationReport {
        Objects.requireNonNull(errors, "errors must not be null");
        Objects.requireNonNull(warnings, "warnings must not be null");
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }

    public boolean exceedsDnsLookupLimit() {
        return dnsLookupCount > maxDnsLookups;
    }
}
