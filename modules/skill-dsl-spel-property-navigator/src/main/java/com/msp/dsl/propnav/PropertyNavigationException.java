package com.msp.dsl.propnav;

/**
 * Thrown when a property path expression is malformed or cannot be navigated on a target object graph.
 */
public class PropertyNavigationException extends RuntimeException {

    public PropertyNavigationException(String message) {
        super(message);
    }

    public PropertyNavigationException(String message, Throwable cause) {
        super(message, cause);
    }
}
