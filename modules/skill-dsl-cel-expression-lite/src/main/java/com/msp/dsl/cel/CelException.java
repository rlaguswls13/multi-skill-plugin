package com.msp.dsl.cel;

/**
 * Thrown when a CEL-lite expression fails to parse or evaluate.
 */
public class CelException extends RuntimeException {

    public CelException(String message) {
        super(message);
    }

    public CelException(String message, Throwable cause) {
        super(message, cause);
    }
}
