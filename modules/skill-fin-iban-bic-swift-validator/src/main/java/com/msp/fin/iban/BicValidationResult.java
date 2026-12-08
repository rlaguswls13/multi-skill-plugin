package com.msp.fin.iban;

/**
 * Structured result of an ISO 9362 BIC/SWIFT validation check.
 */
public record BicValidationResult(
        boolean valid,
        String normalizedBic,
        String bankCode,
        String countryCode,
        String locationCode,
        String branchCode,
        String errorReason
) {

    public static BicValidationResult ok(String normalizedBic) {
        String branch = normalizedBic.length() == 11 ? normalizedBic.substring(8, 11) : "XXX";
        return new BicValidationResult(
                true,
                normalizedBic,
                normalizedBic.substring(0, 4),
                normalizedBic.substring(4, 6),
                normalizedBic.substring(6, 8),
                branch,
                null);
    }

    public static BicValidationResult invalid(String normalizedBic, String reason) {
        return new BicValidationResult(false, normalizedBic, null, null, null, null, reason);
    }
}
