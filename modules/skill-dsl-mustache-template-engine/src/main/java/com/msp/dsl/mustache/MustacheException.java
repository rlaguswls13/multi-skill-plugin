package com.msp.dsl.mustache;

/**
 * Exception thrown when compiling a malformed Mustache template.
 */
public class MustacheException extends RuntimeException {

    public MustacheException(String message) {
        super(message);
    }
}
