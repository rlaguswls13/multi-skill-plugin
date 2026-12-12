package com.msp.cloud.secretresolver;

/**
 * Behavior when a secret placeholder has no value in its source and no default fallback.
 */
public enum ResolutionMode {
    /** Throw {@link SecretResolutionException} immediately on missing keys or files. */
    STRICT,
    /** Preserve the original {@code ${...}} placeholder text unchanged. */
    LENIENT
}
