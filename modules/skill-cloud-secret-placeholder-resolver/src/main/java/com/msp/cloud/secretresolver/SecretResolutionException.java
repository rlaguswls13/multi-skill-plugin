package com.msp.cloud.secretresolver;

/**
 * Thrown when secret placeholder resolution fails due to a missing key (in {@link ResolutionMode#STRICT}),
 * circular reference, unreadable secret file, unknown scheme, or malformed placeholder syntax.
 */
public final class SecretResolutionException extends RuntimeException {

    public SecretResolutionException(String message) {
        super(message);
    }

    public SecretResolutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
