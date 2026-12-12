package com.msp.dsl.jmespath;

/**
 * Thrown when a JMESPath-lite query cannot be parsed or evaluated.
 */
public class JmesPathException extends RuntimeException {

    public JmesPathException(String message) {
        super(message);
    }

    public JmesPathException(String message, Throwable cause) {
        super(message, cause);
    }
}
