package com.msp.fmt.jsontransform;

/**
 * Thrown when a declarative JSON transform specification is invalid or cannot be applied.
 */
public final class TransformException extends RuntimeException {

    public TransformException(String message) {
        super(message);
    }

    public TransformException(String message, Throwable cause) {
        super(message, cause);
    }
}
