package com.msp.dsl.rpn;

/**
 * Thrown when an infix expression cannot be parsed into RPN or evaluated.
 */
public class RpnException extends RuntimeException {

    public RpnException(String message) {
        super(message);
    }

    public RpnException(String message, Throwable cause) {
        super(message, cause);
    }
}
