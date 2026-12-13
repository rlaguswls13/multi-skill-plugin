package com.msp.crypto.x509san;

import java.util.List;
import java.util.Optional;

/**
 * Structured Subject Alternative Names extracted from an {@link java.security.cert.X509Certificate}.
 */
public record ExtractedSans(
        List<String> dnsNames,
        List<String> ipAddresses,
        List<String> uris,
        List<String> emails,
        Optional<String> commonName,
        List<SanEntry> allEntries
) {

    public ExtractedSans {
        dnsNames = dnsNames == null ? List.of() : List.copyOf(dnsNames);
        ipAddresses = ipAddresses == null ? List.of() : List.copyOf(ipAddresses);
        uris = uris == null ? List.of() : List.copyOf(uris);
        emails = emails == null ? List.of() : List.copyOf(emails);
        commonName = commonName == null ? Optional.empty() : commonName;
        allEntries = allEntries == null ? List.of() : List.copyOf(allEntries);
    }

    public boolean hasSanEntries() {
        return !dnsNames.isEmpty() || !ipAddresses.isEmpty() || !uris.isEmpty() || !emails.isEmpty();
    }

    /**
     * Returns SAN DNS names if present; otherwise falls back to Subject CN (per RFC 6125 legacy behavior).
     */
    public List<String> effectiveHostnames() {
        if (!dnsNames.isEmpty()) {
            return dnsNames;
        }
        return commonName.map(List::of).orElse(List.of());
    }
}
