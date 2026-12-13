package com.msp.dsl.handlebars;

/**
 * Thrown when a Handlebars template cannot be parsed or rendered.
 */
public class HandlebarsException extends RuntimeException {

    public HandlebarsException(String message) {
        super(message);
    }

    public HandlebarsException(String message, Throwable cause) {
        super(message, cause);
    }
}
