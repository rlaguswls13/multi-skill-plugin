package com.msp.dsl.pratt;

/**
 * Exception thrown when tokenizing, parsing, or evaluating an expression fails.
 */
public class ExpressionException extends RuntimeException {

    private final int position;

    public ExpressionException(String message) {
        this(message, -1);
    }

    public ExpressionException(String message, int position) {
        super(position >= 0 ? message + " (at position " + position + ")" : message);
        this.position = position;
    }

    public int position() {
        return position;
    }
}
