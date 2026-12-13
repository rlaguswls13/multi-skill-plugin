package com.msp.crypto.csr;

import java.util.ArrayList;
import java.util.List;

/**
 * X.509 Distinguished Name subject attributes for a PKCS#10 CSR.
 */
public record CsrSubject(
        String commonName,
        String organization,
        String organizationalUnit,
        String country,
        String locality,
        String state
) {

    public CsrSubject {
        if (commonName == null || commonName.isBlank()) {
            throw new IllegalArgumentException("commonName (CN) must not be null or blank");
        }
        commonName = commonName.trim();
        organization = normalizeOptional(organization);
        organizationalUnit = normalizeOptional(organizationalUnit);
        country = normalizeOptional(country);
        if (country != null && !country.matches("^[A-Za-z]{2}$")) {
            throw new IllegalArgumentException("country (C) must be a 2-letter ISO 3166-1 code: " + country);
        }
        if (country != null) {
            country = country.toUpperCase();
        }
        locality = normalizeOptional(locality);
        state = normalizeOptional(state);
    }

    public static CsrSubject ofCommonName(String commonName) {
        return new CsrSubject(commonName, null, null, null, null, null);
    }

    public String toDnString() {
        List<String> parts = new ArrayList<>();
        if (country != null) parts.add("C=" + country);
        if (state != null) parts.add("ST=" + state);
        if (locality != null) parts.add("L=" + locality);
        if (organization != null) parts.add("O=" + organization);
        if (organizationalUnit != null) parts.add("OU=" + organizationalUnit);
        parts.add("CN=" + commonName);
        return String.join(", ", parts);
    }

    private static String normalizeOptional(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.trim();
    }
}
