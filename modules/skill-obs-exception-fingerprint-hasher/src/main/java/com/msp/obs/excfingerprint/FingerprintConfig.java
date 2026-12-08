package com.msp.obs.excfingerprint;

import java.util.List;
import java.util.Objects;

/**
 * Configuration for Sentry-style exception fingerprinting.
 */
public record FingerprintConfig(
        int maxFrames,
        List<String> ignoredPackagePrefixes,
        boolean includeNormalizedMessage,
        boolean unwrapRootCause
) {
    public static final List<String> DEFAULT_IGNORED_PREFIXES = List.of(
            "java.",
            "javax.",
            "jakarta.",
            "sun.",
            "jdk.",
            "org.springframework.",
            "org.apache.",
            "org.hibernate.",
            "io.netty.",
            "reactor.",
            "kotlin.",
            "scala."
    );

    public FingerprintConfig {
        if (maxFrames <= 0) {
            throw new IllegalArgumentException("maxFrames must be > 0: " + maxFrames);
        }
        Objects.requireNonNull(ignoredPackagePrefixes, "ignoredPackagePrefixes must not be null");
        ignoredPackagePrefixes = List.copyOf(ignoredPackagePrefixes);
    }

    public static FingerprintConfig defaults() {
        return new FingerprintConfig(5, DEFAULT_IGNORED_PREFIXES, true, true);
    }
}
