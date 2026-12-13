package com.msp.val.krid;

/**
 * Immutable validation result for a South Korean driver's license number ({@code RR-YY-XXXXXX-CC}).
 */
public record DriverLicenseValidationResult(
        boolean valid,
        String normalized,
        String regionCode,
        String regionName,
        int issueYearTwoDigit,
        String serialNumber,
        String checkDigits,
        String errorReason) {

    public static DriverLicenseValidationResult invalid(String normalized, String errorReason) {
        return new DriverLicenseValidationResult(false, normalized, null, null, -1, null, null, errorReason);
    }
}
