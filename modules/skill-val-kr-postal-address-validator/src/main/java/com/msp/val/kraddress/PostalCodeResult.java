package com.msp.val.kraddress;

/**
 * Result of validating a 5-digit South Korean postal code.
 */
public record PostalCodeResult(
        boolean valid,
        String normalizedCode,
        KoreanRegion region,
        String errorReason) {

    public static PostalCodeResult ok(String normalizedCode, KoreanRegion region) {
        return new PostalCodeResult(true, normalizedCode, region, null);
    }

    public static PostalCodeResult invalid(String normalizedCode, String errorReason) {
        return new PostalCodeResult(false, normalizedCode, null, errorReason);
    }
}
