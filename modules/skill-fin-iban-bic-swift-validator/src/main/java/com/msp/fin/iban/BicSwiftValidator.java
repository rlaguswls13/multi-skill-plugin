package com.msp.fin.iban;

import java.util.regex.Pattern;

/**
 * ISO 9362 BIC/SWIFT 8-character and 11-character business identifier code validator.
 */
public final class BicSwiftValidator {

    /**
     * ISO 9362 format: 4-letter bank code + 2-letter ISO 3166 country code
     * + 2-alphanumeric location code + optional 3-alphanumeric branch code.
     */
    private static final Pattern BIC_PATTERN = Pattern.compile("^[A-Z]{4}[A-Z]{2}[A-Z0-9]{2}([A-Z0-9]{3})?$");

    private BicSwiftValidator() {
    }

    /**
     * Validates a BIC/SWIFT code (8 or 11 characters).
     */
    public static BicValidationResult validate(String bic) {
        if (bic == null || bic.isBlank()) {
            return BicValidationResult.invalid("", "BIC/SWIFT code must not be null or blank");
        }
        String normalized = bic.trim().toUpperCase();
        if (normalized.length() != 8 && normalized.length() != 11) {
            return BicValidationResult.invalid(normalized,
                    "BIC/SWIFT length must be 8 or 11 characters, got " + normalized.length());
        }
        if (!BIC_PATTERN.matcher(normalized).matches()) {
            return BicValidationResult.invalid(normalized,
                    "BIC/SWIFT does not match ISO 9362 pattern (4 letters + 2 letters + 2 alnum [+ 3 alnum])");
        }
        return BicValidationResult.ok(normalized);
    }

    public static boolean isValid(String bic) {
        return validate(bic).valid();
    }

    /**
     * Validates and normalizes a BIC/SWIFT code to its 11-character form (padding 8-char BICs with {@code XXX}).
     */
    public static String toBic11(String bic) {
        BicValidationResult result = validate(bic);
        if (!result.valid()) {
            throw new IllegalArgumentException("Invalid BIC/SWIFT: " + result.errorReason());
        }
        return result.normalizedBic().length() == 8
                ? result.normalizedBic() + "XXX"
                : result.normalizedBic();
    }
}
