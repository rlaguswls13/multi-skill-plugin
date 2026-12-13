package com.msp.net.tlsprobe;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Inspected metadata and expiry D-Day information for a single X.509 certificate.
 */
public record CertificateInfo(
        String subjectDn,
        String issuerDn,
        String serialHex,
        Instant notBefore,
        Instant notAfter,
        long daysUntilExpiry,
        ExpiryStatus status,
        List<String> subjectAlternativeNames,
        String signatureAlgorithm,
        String sha256Fingerprint,
        boolean selfSigned
) {
    public CertificateInfo {
        Objects.requireNonNull(subjectDn, "subjectDn must not be null");
        Objects.requireNonNull(issuerDn, "issuerDn must not be null");
        Objects.requireNonNull(serialHex, "serialHex must not be null");
        Objects.requireNonNull(notBefore, "notBefore must not be null");
        Objects.requireNonNull(notAfter, "notAfter must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(subjectAlternativeNames, "subjectAlternativeNames must not be null");
        subjectAlternativeNames = List.copyOf(subjectAlternativeNames);
        Objects.requireNonNull(signatureAlgorithm, "signatureAlgorithm must not be null");
        Objects.requireNonNull(sha256Fingerprint, "sha256Fingerprint must not be null");
    }

    public boolean isValid() {
        return status == ExpiryStatus.VALID || status == ExpiryStatus.EXPIRING_SOON;
    }

    public boolean isExpiringSoon() {
        return status == ExpiryStatus.EXPIRING_SOON;
    }

    public boolean isExpired() {
        return status == ExpiryStatus.EXPIRED;
    }
}
