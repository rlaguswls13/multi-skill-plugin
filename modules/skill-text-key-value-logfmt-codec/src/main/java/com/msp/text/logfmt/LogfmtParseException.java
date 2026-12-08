package com.msp.text.logfmt;

/**
 * Thrown when a logfmt line violates syntax rules (e.g., unterminated quotes,
 * invalid escape sequences, or stray characters after a closing quote).
 */
public class LogfmtParseException extends IllegalArgumentException {

    private final int position;

    public LogfmtParseException(String message, int position) {
        super(message + " (at position " + position + ")");
        this.position = position;
    }

    public int position() {
        return position;
    }
}
