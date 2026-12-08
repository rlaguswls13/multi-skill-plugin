package com.msp.sql.fingerprint;

import java.util.Objects;

/**
 * Canonicalized SQL query fingerprint and its deterministic SHA-256 identifier.
 *
 * @param normalizedSql canonicalized SQL fingerprint (comments stripped, literals replaced with {@code ?},
 *                      {@code IN (...)} folded to {@code in (?+)}, whitespace collapsed, lowercased)
 * @param sha256Id      64-character lowercase hexadecimal SHA-256 digest of {@code normalizedSql}
 */
public record SqlFingerprint(
        String normalizedSql,
        String sha256Id
) {
    public SqlFingerprint {
        Objects.requireNonNull(normalizedSql, "normalizedSql must not be null");
        Objects.requireNonNull(sha256Id, "sha256Id must not be null");
    }

    /**
     * Returns a compact 16-character prefix of the SHA-256 fingerprint ID suitable for logs and metrics tags.
     */
    public String shortId() {
        return sha256Id.length() >= 16 ? sha256Id.substring(0, 16) : sha256Id;
    }
}
