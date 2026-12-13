package com.msp.dsl.jinja;

/**
 * Thrown when a Jinja template fails to parse or evaluate.
 */
public class JinjaException extends RuntimeException {

    public JinjaException(String message) {
        super(message);
    }

    public JinjaException(String message, Throwable cause) {
        super(message, cause);
    }
}
