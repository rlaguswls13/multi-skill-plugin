package com.msp.dsl.jqlite;

/**
 * Thrown when a jq-lite filter expression cannot be parsed or evaluated.
 */
public class JqException extends RuntimeException {

    public JqException(String message) {
        super(message);
    }

    public JqException(String message, Throwable cause) {
        super(message, cause);
    }
}
