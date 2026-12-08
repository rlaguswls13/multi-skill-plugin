package com.msp.val.maskpolicy;

/**
 * Field-level masking strategies supported by {@link DataMaskingPolicyEngine}.
 */
public enum MaskingStrategy {
    /**
     * Keeps the first N and last M characters and replaces the middle with asterisks.
     */
    PARTIAL_KEEP_ENDS,
    /**
     * Masks the local part of an email address while preserving the domain (e.g. {@code a***@example.com}).
     */
    EMAIL_MASK,
    /**
     * Masks the middle digits of a phone number while preserving prefix and last 4 digits.
     */
    PHONE_MASK,
    /**
     * Replaces the value with its deterministic lowercase hex SHA-256 digest (with optional salt).
     */
    SHA256_HASH,
    /**
     * Replaces the value with a fixed redaction token (default {@code [REDACTED]}).
     */
    REDACT,
    /**
     * Replaces the field value with {@code null} while retaining the key.
     */
    NULLIFY
}
