package com.msp.obs.excfingerprint;

import java.util.List;

/**
 * Result of Sentry-style exception fingerprinting.
 */
public record ExceptionFingerprint(
        String fingerprintHex,
        String rootCauseClass,
        String normalizedMessage,
        List<String> significantFrames,
        String canonicalSignature
) {
}
