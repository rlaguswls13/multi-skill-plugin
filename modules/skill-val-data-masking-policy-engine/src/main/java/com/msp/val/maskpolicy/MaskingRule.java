package com.msp.val.maskpolicy;

/**
 * Declarative masking rule binding a field path pattern to a {@link MaskingStrategy} and strategy parameters.
 * <p>
 * Pattern syntax:
 * <ul>
 *   <li>Unqualified field name (no dot, e.g. {@code "password"}): matches that key at any nesting depth.</li>
 *   <li>Dot-separated path (e.g. {@code "customer.email"}, {@code "users.*.ssn"}): matches exact path segments,
 *       with {@code *} matching any single segment (including list elements) and {@code **} matching zero or more segments.</li>
 * </ul>
 */
public record MaskingRule(
        String fieldPattern,
        MaskingStrategy strategy,
        int keepPrefix,
        int keepSuffix,
        String redactText,
        String hashSalt
) {
    public static final String DEFAULT_REDACT_TEXT = "[REDACTED]";

    public MaskingRule {
        if (fieldPattern == null || fieldPattern.isBlank()) {
            throw new IllegalArgumentException("Field pattern must not be null or blank");
        }
        if (strategy == null) {
            throw new IllegalArgumentException("Masking strategy must not be null");
        }
        if (keepPrefix < 0 || keepSuffix < 0) {
            throw new IllegalArgumentException("keepPrefix and keepSuffix must be non-negative");
        }
        fieldPattern = fieldPattern.trim();
        redactText = redactText == null ? DEFAULT_REDACT_TEXT : redactText;
        hashSalt = hashSalt == null ? "" : hashSalt;
    }

    public static MaskingRule of(String fieldPattern, MaskingStrategy strategy) {
        return new MaskingRule(fieldPattern, strategy, 2, 2, DEFAULT_REDACT_TEXT, "");
    }

    public static MaskingRule partialKeepEnds(String fieldPattern, int keepPrefix, int keepSuffix) {
        return new MaskingRule(fieldPattern, MaskingStrategy.PARTIAL_KEEP_ENDS, keepPrefix, keepSuffix, DEFAULT_REDACT_TEXT, "");
    }

    public static MaskingRule redact(String fieldPattern, String redactText) {
        return new MaskingRule(fieldPattern, MaskingStrategy.REDACT, 0, 0, redactText, "");
    }

    public static MaskingRule sha256(String fieldPattern, String salt) {
        return new MaskingRule(fieldPattern, MaskingStrategy.SHA256_HASH, 0, 0, DEFAULT_REDACT_TEXT, salt);
    }
}
