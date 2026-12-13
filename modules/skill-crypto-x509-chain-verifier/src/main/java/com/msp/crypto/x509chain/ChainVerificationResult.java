package com.msp.crypto.x509chain;

import java.security.cert.X509Certificate;
import java.util.List;

/**
 * Result of ordering and verifying an X.509 certificate chain.
 */
public record ChainVerificationResult(
        boolean valid,
        List<X509Certificate> orderedChain,
        List<String> errors
) {

    public ChainVerificationResult {
        orderedChain = orderedChain == null ? List.of() : List.copyOf(orderedChain);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public static ChainVerificationResult ok(List<X509Certificate> orderedChain) {
        return new ChainVerificationResult(true, orderedChain, List.of());
    }

    public static ChainVerificationResult fail(List<X509Certificate> orderedChain, List<String> errors) {
        return new ChainVerificationResult(false, orderedChain, errors);
    }
}
