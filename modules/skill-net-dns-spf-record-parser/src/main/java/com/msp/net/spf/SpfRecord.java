package com.msp.net.spf;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Parsed RFC 7208 SPF TXT record with extracted mechanisms, modifiers, and validation report.
 */
public record SpfRecord(
        String rawRecord,
        String version,
        List<SpfMechanism> mechanisms,
        Map<String, SpfModifier> modifiers,
        SpfValidationReport validation
) {
    public SpfRecord {
        Objects.requireNonNull(rawRecord, "rawRecord must not be null");
        Objects.requireNonNull(mechanisms, "mechanisms must not be null");
        Objects.requireNonNull(modifiers, "modifiers must not be null");
        Objects.requireNonNull(validation, "validation must not be null");
        mechanisms = List.copyOf(mechanisms);
        modifiers = Collections.unmodifiableMap(new LinkedHashMap<>(modifiers));
    }

    public boolean isValid() {
        return validation.valid();
    }

    public int dnsLookupCount() {
        return validation.dnsLookupCount();
    }

    public boolean exceedsDnsLookupLimit() {
        return validation.exceedsDnsLookupLimit();
    }

    public Optional<String> redirectTarget() {
        SpfModifier mod = modifiers.get("redirect");
        return mod != null ? Optional.of(mod.value()) : Optional.empty();
    }

    public Optional<String> explanationDomain() {
        SpfModifier mod = modifiers.get("exp");
        return mod != null ? Optional.of(mod.value()) : Optional.empty();
    }

    public Optional<SpfQualifier> allQualifier() {
        return mechanisms.stream()
                .filter(m -> m.type() == SpfMechanismType.ALL)
                .map(SpfMechanism::qualifier)
                .findFirst();
    }
}
