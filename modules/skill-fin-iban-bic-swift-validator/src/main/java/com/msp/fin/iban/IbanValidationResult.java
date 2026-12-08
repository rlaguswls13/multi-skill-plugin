package com.msp.fin.iban;

/**
 * Structured result of an ISO 13616 IBAN validation check.
 */
public record IbanValidationResult(
        boolean valid,
        String normalizedIban,
        String countryCode,
        String checkDigits,
        String bban,
        String errorReason
) {

    public static IbanValidationResult ok(String normalizedIban) {
        return new IbanValidationResult(
                true,
                normalizedIban,
                normalizedIban.substring(0, 2),
                normalizedIban.substring(2, 4),
                normalizedIban.substring(4),
                null);
    }

    public static IbanValidationResult invalid(String normalizedIban, String reason) {
        return new IbanValidationResult(false, normalizedIban, null, null, null, reason);
    }
}
