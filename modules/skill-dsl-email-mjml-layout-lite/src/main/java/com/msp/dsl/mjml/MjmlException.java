package com.msp.dsl.mjml;

/**
 * Thrown when an MJML-lite email template is malformed or violates security constraints.
 */
public class MjmlException extends RuntimeException {

    public MjmlException(String message) {
        super(message);
    }

    public MjmlException(String message, Throwable cause) {
        super(message, cause);
    }
}
