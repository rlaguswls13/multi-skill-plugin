package com.msp.crypto.hotp;

/**
 * Result of verifying an HOTP code against a look-ahead counter window.
 *
 * @param valid          true if the provided OTP matched a counter within the look-ahead window
 * @param matchedCounter the exact counter that matched, or -1 if invalid
 * @param nextCounter    the counter value the server should persist next ({@code matchedCounter + 1} on match)
 */
public record HotpVerificationResult(boolean valid, long matchedCounter, long nextCounter) {

    public static HotpVerificationResult matched(long matchedCounter) {
        return new HotpVerificationResult(true, matchedCounter, matchedCounter + 1);
    }

    public static HotpVerificationResult rejected(long currentCounter) {
        return new HotpVerificationResult(false, -1L, currentCounter);
    }
}
