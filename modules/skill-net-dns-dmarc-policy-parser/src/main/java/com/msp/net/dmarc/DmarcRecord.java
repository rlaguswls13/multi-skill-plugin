package com.msp.net.dmarc;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Parsed RFC 7489 DMARC policy record with resolved defaults and validation report.
 */
public record DmarcRecord(
        String rawRecord,
        String version,
        DmarcPolicy policy,
        DmarcPolicy subdomainPolicy,
        boolean subdomainPolicyExplicit,
        int percentage,
        DmarcAlignmentMode dkimAlignment,
        DmarcAlignmentMode spfAlignment,
        List<DmarcReportUri> aggregateReportUris,
        List<DmarcReportUri> forensicReportUris,
        List<String> failureReportingOptions,
        String reportFormat,
        long reportIntervalSeconds,
        Map<String, String> rawTags,
        DmarcValidationReport validation
) {
    public DmarcRecord {
        Objects.requireNonNull(rawRecord, "rawRecord must not be null");
        Objects.requireNonNull(aggregateReportUris, "aggregateReportUris must not be null");
        Objects.requireNonNull(forensicReportUris, "forensicReportUris must not be null");
        Objects.requireNonNull(failureReportingOptions, "failureReportingOptions must not be null");
        Objects.requireNonNull(rawTags, "rawTags must not be null");
        Objects.requireNonNull(validation, "validation must not be null");
        aggregateReportUris = List.copyOf(aggregateReportUris);
        forensicReportUris = List.copyOf(forensicReportUris);
        failureReportingOptions = List.copyOf(failureReportingOptions);
        rawTags = Collections.unmodifiableMap(new LinkedHashMap<>(rawTags));
    }

    public boolean isValid() {
        return validation.valid();
    }

    public DmarcPolicy effectiveSubdomainPolicy() {
        return subdomainPolicy != null ? subdomainPolicy : policy;
    }

    public boolean isEnforcing() {
        return policy != null && policy.isEnforcing() && percentage > 0;
    }

    public boolean hasAggregateReporting() {
        return !aggregateReportUris.isEmpty();
    }
}
